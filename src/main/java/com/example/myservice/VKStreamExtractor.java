
package com.example.myservice;

import org.schabi.newpipe.extractor.StreamingService;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ExtractionException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.linkhandler.LinkHandler;
import org.schabi.newpipe.extractor.stream.StreamExtractor;
import org.schabi.newpipe.extractor.stream.StreamType;
import org.schabi.newpipe.extractor.stream.VideoStream;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.MediaFormat;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class VKStreamExtractor extends StreamExtractor {

    private VKApi.VideoData videoData;
    private String embedUrl;

    public VKStreamExtractor(
            final StreamingService service,
            final LinkHandler linkHandler) {
        super(service, linkHandler);
    }

    @Override
    public void onFetchPage(final Downloader downloader)
            throws IOException, ExtractionException {

        final String[] ids =
                VKApi.extractVideoIds(getId());

        embedUrl = VKApi.buildEmbedUrl(ids[0], ids[1]);

        final Response response = downloader.get(
                embedUrl,
                Collections.singletonMap(
                        "Referer",
                        Collections.singletonList("https://vkvideo.ru/")
                )
        );

        if (response.responseCode() < 200
                || response.responseCode() >= 300) {
            throw new ExtractionException(
                    "VK returned HTTP " + response.responseCode()
            );
        }

        videoData = VKApi.parsePage(response.responseBody());
    }

    @Override
    public String getName() {
        return videoData.title != null
                ? videoData.title : "VK video";
    }

    @Override
    public String getThumbnailUrl() {
        return videoData.thumbnailUrl;
    }

    @Override
    public String getUploaderName() {
        return "VK";
    }

    @Override
    public String getUploaderUrl() {
        return "https://vkvideo.ru/";
    }

    @Override
    public List<VideoStream> getVideoStreams() {
        final List<VideoStream> streams = new ArrayList<>();

        for (final java.util.Map.Entry<String, String> entry
                : videoData.files.entrySet()) {

            final String key = entry.getKey();
            final String url = entry.getValue();

            if (url == null || !url.startsWith("http")) {
                continue;
            }

            if (key.matches("(?:mp4_|url)\\d{3,4}")) {
                final String resolution =
                        key.replace("mp4_", "").replace("url", "");

                streams.add(new VideoStream.Builder()
                        .setId("vk-" + key)
                        .setContent(url, true)
                        .setMediaFormat(MediaFormat.MPEG_4)
                        .setIsVideoOnly(false)
                        .setResolution(resolution + "p")
                        .build());
            }
        }

        return streams;
    }
        @Override
    public List<AudioStream> getAudioStreams() {
        return Collections.emptyList();
    }

    @Override
public List<VideoStream> getVideoOnlyStreams() {
    return Collections.emptyList();
}
    
    @Override
    public StreamType getStreamType() {
        return StreamType.VIDEO_STREAM;
    }

    @Override
    public long getLength() {
        return videoData.duration;
    }
}

