
package com.example.myservice;

import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandlerFactory;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class VKLinkHandlerFactory extends LinkHandlerFactory {

    private static final Pattern VIDEO_PATTERN = Pattern.compile(
        "^https?://(?:www\\.|m\\.)?(?:vk\\.com|vk\\.ru|vkvideo\\.ru)/video(-?\\d+_\\d+)(?:[/?#].*)?$",
        Pattern.CASE_INSENSITIVE
    );

    @Override
    public String getId(final String url) throws ParsingException {
        final Matcher matcher = VIDEO_PATTERN.matcher(url);

        if (!matcher.matches()) {
            throw new ParsingException("Invalid VK video URL: " + url);
        }

        return matcher.group(1);
    }

    @Override
    public String getUrl(final String id) {
        return "https://vkvideo.ru/video" + id;
    }

    @Override
    public boolean onAcceptUrl(final String url) {
        return url != null && VIDEO_PATTERN.matcher(url).matches();
    }
}
