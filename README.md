# PipePipe Plugin Template

Starting point for a third-party [PipePipe](https://github.com/InfinityLoop1308/PipePipe) service plugin. A plugin adds one `StreamingService` to the app. Plugins run inside PipePipe with the app's permissions, so users should only install code they trust.

The [plugin guide](https://priveetee.github.io/Docs-PipePipe/plugin-guide/) explains how PipePipe uses the data your service provides. For a first working version, follow [A minimal plugin](https://priveetee.github.io/Docs-PipePipe/plugin-guide/minimum.html) to add search and playback.

## Requirements

- JDK 25 (Gradle downloads it automatically if missing)
- Android SDK with `build-tools;37.0.0` and `platforms;android-36`. Set `sdk.dir` in `local.properties` or `ANDROID_HOME`.

## Make it yours

1. Rename the package `com.example.myservice`, the classes, and `rootProject.name` in `settings.gradle`.
2. Edit `src/main/resources/plugin.json` (see below).
3. Implement `MyService`. Capabilities you don't support can return `null`; start with `getStreamLHFactory()` and `getStreamExtractor()`.

By default the plugin compiles against the extractor's `main` branch through JitPack (`extractorVersion` in `gradle.properties`). To build against a local checkout, put `extractorDir=../PipePipeExtractor` into `local.properties`.

## Libraries provided by the host

The plugin package contains only your own code. These libraries are `compileOnly` in `build.gradle` and are provided by PipePipe at runtime: the extractor, nanojson, jsoup, commons-lang3 and spotbugs-annotations. The versions in `gradle.properties` are the ones current hosts ship, but PipePipe does not guarantee them: stick to long-stable APIs. Any other library is not available at runtime, so implement what you need yourself.

## Developing against API 1.3

API 1.3 hosts still accept plugins targeting API 1.0 through 1.2. Declare API
`1.3` when using the new exception types. The host provides the exception classes.

- `ParsingException` no longer catches unavailable or unsupported content, or login requirements.
- Catch `AccessRestrictedException` for login, age, region, private and paid restrictions.
  These are separate from `ContentNotAvailableException`. Premium exceptions extend `PaidContentException`.
- `WebViewUnavailableException` now extends `EnvironmentException`.
- `ChannelExtractor.getTabs()` can throw `ContentNotSupportedException` in addition to `ParsingException`.
  For optional fields such as `StreamExtractor.getUploaderUrl()`, use the documented empty value
  when the field is unsupported.
- Read string settings with `getString(key)`; defaults come from `plugin.json`.

## plugin.json

| Field | Rules |
| ----- | ----- |
| `pluginId` | Reverse domain, `[a-z0-9_.]`, at most 128 chars. Never change it after release. |
| `legacyServiceId` | Optional integer. Only for compatible replacements: 1 = SoundCloud, 2 = media.ccc.de, 3 = PeerTube, 4 = Bandcamp. Omit for other services. |
| `name` | Must equal the `StreamingService` name. |
| `versionCode` | Integer, increase with every release. |
| `versionName` | Shown to users. |
| `apiVersion` | `major.minor` of the plugin API you build against. Currently `1.3`. A host loads plugins with the same major and a minor not above its own. |
| `author` | Required. Shown in the plugin list. |
| `entryClass` | Class implementing `PipePipePlugin`. |
| `issueUrl` | Optional, https. Where users report bugs of your plugin. When a failure comes from your code, PipePipe sends the user here instead of its own tracker; without it they are told to reach you by the author name. |
| `description` | Optional. |
| `icon` | Optional, path of a PNG/WebP in the package. Square, single color, transparent background, at most 512 px. The app tints it. |
| `settings` | Optional list of settings, each `{"key", "type", "title", "summary", "default"}`; `summary` and `default` are optional. The app renders them; read the values with `context.getPreferences()` (see `MyService.getBaseUrl()`). Types: `string` and `boolean`; since API 1.2 also `select` (pick one) and `multiselect` (pick any). Both need `values`, a list whose items are a string or `{"value": "...", "title": "..."}` (the stored value and the text shown). The `default` of `select` is one of the values, the one of `multiselect` an array of values. Read `select` with `getString` and `multiselect` with `getStringSet`; a stored value removed from `values` in a later version is ignored. Example: `{"key": "quality", "type": "select", "title": "Quality", "values": ["1080p", {"value": "720", "title": "720p"}], "default": "1080p"}`. |
| `login` | Optional account declaration. Cookie login is the default; API 1.2 adds manually entered access tokens and custom login titles and instructions. See the account examples below. |
| `theme` | Optional primary colors, applied by the app as an overlay on its light, dark and black themes while your service is selected: `{"light": "#F57C00", "dark": "#A35300"}`. Colors are `#RRGGBB`. At least one of `light` and `dark` is needed, a missing one is taken from the other; the black theme uses `dark`. The status bar uses the primary color; the accent color is black in the light theme and white in the dark theme, and cannot be configured. |

The `serviceId` passed to `createService` must be handed to the `StreamingService` constructor unchanged. By default the host derives it from `pluginId`. Declaring `legacyServiceId` commits your plugin to handling the original service’s saved URLs, subscriptions, playlists and history. Only one implementation can be installed at a time. Updates cannot add, remove or change this declaration.

## Account declarations

Cookie login remains compatible with existing declarations. The host opens `url` in a web view,
waits for `cookie` and stores the whole Cookie header under `key` (default `login_cookies`):

```json
"login": {
  "url": "https://example.com/login",
  "cookie": "session"
}
```

For a service that accepts a manually obtained OAuth or other access token, declare API `1.2` or later
and `type: "token"`. No `url` or `cookie` is needed:

```json
"login": {
  "type": "token",
  "key": "service_token",
  "title": "Service OAuth token",
  "summary": "Paste your access token without the Bearer prefix.",
  "functions": [
    {"value": "search", "title": "Use token for search"},
    {"value": "vods", "title": "Use token for videos"}
  ]
}
```

The host creates an account page with a masked token input and a Log out action. The token can
be edited after saving; log out clears it. `key` defaults to `login_token` and can name an existing
string preference to preserve saved credentials. When migrating, move the token field from
`settings` to `login` and keep the same key. Token accounts do not use Cookie overrides,
Cookie refresh or WebView login. The host does not obtain, validate or refresh OAuth tokens.

Optional `title` and `summary` customize the login action and token input instructions for either
account type (API 1.2). Without them the host uses its standard labels. Stored credentials are
never shown as the preference summary.

Since API 1.2, `functions` declares uses of the credentials. Items are strings or objects with
`value` and `title`, as in the example; all are enabled by default. The account page lets users
select a subset. Cookie accounts also provide a manual Cookie override. The host forwards the
effective credentials through `StreamingService.setTokens()` and the selected uses through
`setCookieFunctions()` at startup and after account changes. Plugins must read `getTokens()` and
`getCookieFunctions()` when building requests and update any cached API client when these values
change. The host does not translate uses into a plugin's existing boolean settings. Request
headers and the meaning of each use remain the plugin's responsibility.

The raw stored credentials are also readable through `context.getPreferences()` and observable
with `addChangeListener`. The host reserves the keys `PluginLogin.OVERRIDE_ENABLED_KEY`,
`OVERRIDE_VALUE_KEY` and `FUNCTIONS_KEY` for its account controls; do not use them as `login.key`
or ordinary settings.

## Build, sign, publish

```
./gradlew :tools:genKey      # once, creates signing.key (keep it secret, never commit it)
./gradlew :tools:index       # builds build/repo/<name>-<versionCode>.ppp and build/repo/index.json
```

Use the same key for every release. PipePipe pins the public key on first install and rejects updates signed with another one.

Users discover plugins through [awesome-pipepipe-plugins](https://github.com/InfinityLoop1308/awesome-pipepipe-plugins):

1. Upload the `.ppp` to a stable HTTPS URL, for example a GitHub release asset.
2. Take the entry for your plugin from `build/repo/index.json` and set `package` to that absolute URL. Set `nsfw` to `true` if the content is NSFW; the generated value is always `false`.
3. Open a pull request to awesome-pipepipe-plugins that adds the entry and a row in its table, and links your source code.

`build/repo` is only build output. It may still contain packages of older versions, so check the index before copying an entry.

## CI

`.github/workflows/ci.yml` builds the plugin and generates an index with a throwaway key on every push and pull request.

The throwaway key only validates the build; nothing it signs is published. If you add a release workflow, sign with your permanent key (for example from a repository secret). PipePipe rejects updates signed with a different key than the one used at first install.

## License

GPL-3.0, same as PipePipe. See `LICENSE`.
