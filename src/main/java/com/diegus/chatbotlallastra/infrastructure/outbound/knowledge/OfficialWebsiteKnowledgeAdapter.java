package com.diegus.chatbotlallastra.infrastructure.outbound.knowledge;

import com.diegus.chatbotlallastra.domain.model.AccommodationId;
import com.diegus.chatbotlallastra.domain.model.KnowledgeDocument;
import com.diegus.chatbotlallastra.domain.model.SourceAttribution;
import com.diegus.chatbotlallastra.domain.model.SourceType;
import com.diegus.chatbotlallastra.domain.port.out.KnowledgeIndexPort;
import com.diegus.chatbotlallastra.domain.port.out.KnowledgeIngestionPort;
import com.diegus.chatbotlallastra.infrastructure.configuration.AssistantProperties;
import org.jsoup.Jsoup;
import org.jsoup.parser.Parser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Component
public final class OfficialWebsiteKnowledgeAdapter implements KnowledgeIngestionPort {
    private static final Logger LOGGER = LoggerFactory.getLogger(OfficialWebsiteKnowledgeAdapter.class);
    private static final int CHUNK_SIZE = 1200;

    private final AssistantProperties.Knowledge sources;
    private final KnowledgeIndexPort indexPort;
    private final Duration connectTimeout;
    private final Duration readTimeout;
    private final HttpClient httpClient;
    private final RestClient restClient;

    @Autowired
    public OfficialWebsiteKnowledgeAdapter(
            AssistantProperties properties,
            KnowledgeIndexPort indexPort) {
        this(properties.knowledge(), indexPort,
                Duration.ofMillis(properties.timeouts().connectMs()),
                Duration.ofMillis(properties.timeouts().ragMs()));
    }

    OfficialWebsiteKnowledgeAdapter(
            AssistantProperties.Knowledge sources,
            KnowledgeIndexPort indexPort,
            Duration connectTimeout,
            Duration readTimeout) {
        this.sources = sources;
        this.indexPort = indexPort;
        this.connectTimeout = connectTimeout;
        this.readTimeout = readTimeout;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(connectTimeout)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(readTimeout);
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    @Override
    public void ingestConfiguredContent() {
        List<KnowledgeDocument> documents = new ArrayList<>();
        collectSite(AccommodationId.HOTEL_RURAL, "Hotel Rural La Llastra",
                sources.hotelWebsiteUrl(), sources.hotelSitemapUrl(), documents);
        collectSite(AccommodationId.APARTAMENTOS, "Apartamentos La Llastra de Garaña",
                sources.apartmentsWebsiteUrl(), sources.apartmentsSitemapUrl(), documents);
        if (!documents.isEmpty()) {
            indexPort.index(List.copyOf(documents));
        }
    }

    private void collectSite(
            AccommodationId accommodation,
            String label,
            String websiteUrl,
            String sitemapUrl,
            List<KnowledgeDocument> documents) {
        if (websiteUrl == null || websiteUrl.isBlank()) {
            return;
        }
        URI root = safeUri(websiteUrl);
        if (root == null) {
            LOGGER.warn("Configured knowledge source is invalid; accommodation={}", accommodation);
            return;
        }

        Set<URI> pageUris = new LinkedHashSet<>();
        pageUris.add(root);
        if (sitemapUrl != null && !sitemapUrl.isBlank()) {
            URI sitemap = allowlistedUri(sitemapUrl, root);
            if (sitemap != null) {
                String xml = fetch(sitemap);
                if (xml != null) {
                    Jsoup.parse(xml, "", Parser.xmlParser()).select("loc").forEach(element -> {
                        URI page = allowlistedUri(element.text(), root);
                        if (page != null) {
                            pageUris.add(page);
                        }
                    });
                }
            }
        }

        SourceAttribution source = new SourceAttribution(SourceType.WEB, label, root.toString());
        for (URI pageUri : pageUris) {
            String html = fetch(pageUri);
            if (html == null) {
                continue;
            }
            String text = readableText(html);
            for (String chunk : split(text)) {
                documents.add(new KnowledgeDocument(documentId(accommodation, pageUri, chunk),
                        accommodation, chunk,
                        new SourceAttribution(SourceType.WEB, label, pageUri.toString())));
            }
        }
    }

    private String fetch(URI uri) {
        try {
            return CancelableCall.call(
                    () -> restClient.get().uri(uri).retrieve().body(String.class),
                    readTimeout);
        } catch (RuntimeException exception) {
            LOGGER.warn("Configured website content could not be fetched; capability=knowledge-ingestion");
            return null;
        }
    }

    URI safeUri(String value) {
        try {
            URI uri = URI.create(value).normalize();
            String scheme = uri.getScheme();
            if (!uri.isAbsolute() || uri.getHost() == null || uri.getUserInfo() != null
                    || uri.getRawQuery() != null || uri.getRawFragment() != null
                    || !("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))) {
                return null;
            }
            return uri;
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    URI allowlistedUri(String value, URI root) {
        URI uri = safeUri(value);
        if (uri == null || !uri.getHost().equalsIgnoreCase(root.getHost())
                || !uri.getScheme().equalsIgnoreCase(root.getScheme())
                || effectivePort(uri) != effectivePort(root)) {
            return null;
        }
        return uri;
    }

    private int effectivePort(URI uri) {
        return uri.getPort() < 0 ? ("https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80) : uri.getPort();
    }

    String readableText(String html) {
        var document = Jsoup.parse(html);
        document.select("script,style,form,noscript,svg,iframe,template").remove();
        return document.body().text().strip();
    }

    List<String> split(String text) {
        if (text.isBlank()) {
            return List.of();
        }
        List<String> chunks = new ArrayList<>();
        int offset = 0;
        while (offset < text.length()) {
            int end = Math.min(offset + CHUNK_SIZE, text.length());
            if (end < text.length()) {
                int boundary = text.lastIndexOf(' ', end);
                if (boundary > offset + CHUNK_SIZE / 2) {
                    end = boundary;
                }
            }
            String chunk = text.substring(offset, end).strip();
            if (!chunk.isEmpty()) {
                chunks.add(chunk);
            }
            offset = end;
            while (offset < text.length() && Character.isWhitespace(text.charAt(offset))) {
                offset++;
            }
        }
        return chunks;
    }

    private String documentId(AccommodationId accommodation, URI source, String content) {
        String value = accommodation + "\n" + source + "\n" + content;
        return UUID.nameUUIDFromBytes(value.getBytes(StandardCharsets.UTF_8)).toString();
    }

    Duration configuredConnectTimeout() {
        return httpClient.connectTimeout().orElseThrow();
    }

    Duration configuredReadTimeout() {
        return readTimeout;
    }
}
