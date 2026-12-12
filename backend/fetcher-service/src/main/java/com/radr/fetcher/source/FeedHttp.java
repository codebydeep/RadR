package com.radr.fetcher.source;



import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import org.springframework.stereotype.Component;

@Component
public class FeedHttp {
    private final ObjectMapper mapper;
    private final HttpClient client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build();
    public FeedHttp(ObjectMapper mapper) { this.mapper=mapper; }
    public JsonNode get(String url,Instant deadline) {
        long seconds=Math.min(15,Duration.between(Instant.now(),deadline).toSeconds());
        if(seconds<1) throw new IllegalStateException("Board import timed out");
        try {
            var request=HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(seconds)).header("Accept","application/json").GET().build();
            var response=client.send(request,HttpResponse.BodyHandlers.ofInputStream());
            try(var body=response.body()) {
                if(response.statusCode()!=200) throw new IllegalStateException("Career provider returned HTTP "+response.statusCode());
                var bytes=body.readNBytes(8_000_001);
                if(bytes.length>8_000_000) throw new IllegalStateException("Provider response is too large");
                return mapper.readTree(bytes);
            }
        } catch(InterruptedException e) { Thread.currentThread().interrupt();throw new IllegalStateException("Career request interrupted"); }
        catch(java.io.IOException e) { throw new IllegalStateException("Could not fetch the career provider"); }
    }
}
