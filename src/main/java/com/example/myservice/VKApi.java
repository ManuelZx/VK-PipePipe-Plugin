
package com.example.myservice;

import com.grack.nanojson.JsonParser;
import org.schabi.newpipe.extractor.exceptions.ParsingException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class VKApi {

    private static final String EMBED_URL =
            "https://vkvideo.ru/video_ext.php";

    private static final Pattern VIDEO_ID_PATTERN =
            Pattern.compile("(?:video)?(-?\\d+)_(\\d+)(?:_([0-9a-f]+))?",
                    Pattern.CASE_INSENSITIVE);

    private static final Pattern PLAYER_PARAMS_PATTERN =
            Pattern.compile(
                    "var\\s+playerParams\\s*=\\s*(\\{.*?\\})\\s*;",
                    Pattern.DOTALL
            );

    private VKApi() {
    }

    public static String buildEmbedUrl(
            final String ownerId,
            final String videoId) {

        return EMBED_URL + "?oid=" + ownerId
                + "&id=" + videoId + "&hd=2";
    }

    public static String[] extractVideoIds(final String input)
            throws ParsingException {

        final Matcher matcher =
                VIDEO_ID_PATTERN.matcher(input);

        if (!matcher.find()) {
            throw new ParsingException(
                    "Could not extract VK video ID: " + input
            );
        }

        return new String[]{
                matcher.group(1),
                matcher.group(2),
                matcher.group(3)
        };
    }

    public static VideoData parsePage(final String html)
            throws ParsingException {

        final VideoData prefetched =
                parsePrefetch(html);

        if (prefetched != null) {
            return prefetched;
        }

        final VideoData legacy =
                parsePlayerParams(html);

        if (legacy != null) {
            return legacy;
        }

        throw new ParsingException(
                "VK did not provide video data. "
                + "No video.get response or playerParams found."
        );
    }

    private static VideoData parsePrefetch(final String html) {

        final String key = "\"apiPrefetchCache\"";
        final int keyPosition = html.indexOf(key);

        if (keyPosition < 0) {
            return null;
        }

        final int start = html.indexOf('[', keyPosition);

        if (start < 0) {
            return null;
        }

        final String json = extractJsonArray(html, start);

        if (json == null) {
            return null;
        }

        try {
            final Object parsed =
                    JsonParser.any().from(json);

            if (!(parsed instanceof List)) {
                return null;
            }

            final List<?> entries = (List<?>) parsed;

            for (final Object entry : entries) {
                final Map<?, ?> entryMap = asMap(entry);

                if (entryMap == null
                        || !"video.get".equals(
                                entryMap.get("method"))) {
                    continue;
                }

                final Map<?, ?> response =
                        asMap(entryMap.get("response"));

                if (response == null) {
                    continue;
                }

                final List<?> items =
                        asList(response.get("items"));

                if (items == null || items.isEmpty()) {
                    continue;
                }

                return createVideoData(
                        asMap(items.get(0))
                );
            }

        } catch (RuntimeException ignored) {
            return null;
        }

        return null;
    }

    private static VideoData parsePlayerParams(
            final String html) {

        final Matcher matcher =
                PLAYER_PARAMS_PATTERN.matcher(html);

        if (!matcher.find()) {
            return null;
        }

        try {
            final Object parsed =
                    JsonParser.any().from(matcher.group(1));

            final Map<?, ?> params = asMap(parsed);

            if (params == null) {
                return null;
            }

            final Object paramsValue = params.get("params");
            Map<?, ?> source = params;

            if (paramsValue instanceof List) {
                final List<?> list = (List<?>) paramsValue;

                if (!list.isEmpty()) {
                    source = asMap(list.get(0));
                }
            }

            if (source == null) {
                return null;
            }

            final Map<String, String> files =
                    new LinkedHashMap<>();

            for (final Map.Entry<?, ?> entry
                    : source.entrySet()) {

                if (entry.getKey() instanceof String
                        && entry.getValue() instanceof String) {

                    files.put(
                            (String) entry.getKey(),
                            (String) entry.getValue()
                    );
                }
            }

            final String poster = firstNonEmpty(
                    stringValue(source.get("jpg")),
                    stringValue(source.get("thumb"))
            );

            return new VideoData(
                    files,
                    firstNonEmpty(
                            stringValue(source.get("md_title")),
                            stringValue(source.get("title"))
                    ),
                    integerValue(source.get("duration")),
                    poster
            );

        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static VideoData createVideoData(
            final Map<?, ?> item) {

        if (item == null) {
            return null;
        }

        final Map<?, ?> rawFiles =
                asMap(item.get("files"));

        if (rawFiles == null) {
            return null;
        }

        final Map<String, String> files =
                new LinkedHashMap<>();

        for (final Map.Entry<?, ?> entry
                : rawFiles.entrySet()) {

            if (entry.getKey() instanceof String
                    && entry.getValue() instanceof String) {

                files.put(
                        (String) entry.getKey(),
                        (String) entry.getValue()
                );
            }
        }

        String poster = null;

        final List<?> images =
                asList(item.get("image"));

        if (images != null) {
            int largestWidth = -1;

            for (final Object image : images) {
                final Map<?, ?> imageMap = asMap(image);

                if (imageMap == null) {
                    continue;
                }

                final String imageUrl =
                        stringValue(imageMap.get("url"));

                final int width =
                        integerValue(imageMap.get("width"));

                if (imageUrl != null && width >= largestWidth) {
                    largestWidth = width;
                    poster = imageUrl;
                }
            }
        }

        return new VideoData(
                files,
                stringValue(item.get("title")),
                integerValue(item.get("duration")),
                poster
        );
    }

    private static String extractJsonArray(
            final String text,
            final int start) {

        int depth = 0;
        boolean inString = false;
        boolean escaped = false;

        for (int i = start; i < text.length(); i++) {
            final char c = text.charAt(i);

            if (inString) {
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == '"') {
                    inString = false;
                }

                continue;
            }

            if (c == '"') {
                inString = true;
            } else if (c == '[') {
                depth++;
            } else if (c == ']') {
                depth--;

                if (depth == 0) {
                    return text.substring(start, i + 1);
                }
            }
        }

        return null;
    }

    private static Map<?, ?> asMap(final Object value) {
        return value instanceof Map
                ? (Map<?, ?>) value : null;
    }

    private static List<?> asList(final Object value) {
        return value instanceof List
                ? (List<?>) value : null;
    }

    private static String stringValue(final Object value) {
        return value instanceof String
                ? (String) value : null;
    }

    private static int integerValue(final Object value) {
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }

        if (value instanceof String) {
            try {
                return Integer.parseInt((String) value);
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }

        return 0;
    }

    private static String firstNonEmpty(
            final String first,
            final String second) {

        return first != null && !first.isEmpty()
                ? first : second;
    }

    public static final class VideoData {

        public final Map<String, String> files;
        public final String title;
        public final int duration;
        public final String thumbnailUrl;

        private VideoData(
                final Map<String, String> files,
                final String title,
                final int duration,
                final String thumbnailUrl) {

            this.files = files;
            this.title = title;
            this.duration = duration;
            this.thumbnailUrl = thumbnailUrl;
        }
    }
}

