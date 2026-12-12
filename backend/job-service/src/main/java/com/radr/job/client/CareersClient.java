package com.radr.job.client;


import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.*;

/** Core owns watch state; fetching and normalization run in the independent careers service. */
@Component
public class CareersClient {
    private final ObjectMapper mapper;
    private final String endpoint;
    private final String key;
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    public CareersClient(ObjectMapper mapper,@Value("${radr.careers-url:http://localhost:8081}") String endpoint,@Value("${radr.service-key:}") String key) {
        this.mapper=mapper;this.endpoint=endpoint;this.key=key;
    }
    public record Board(String url,String slug,boolean eu,String provider) {}
    public record Posting(String id,String role,String url,String location,String description,String employmentType,String department,Instant publishedAt,Instant deadline) {
        public Posting(String id,String role,String url,String location) { this(id,role,url,location,null,null,null,null,null); }
    }
    public record Snapshot(String provider,String company,String boardUrl,List<Posting> postings) {}
    public static Board board(String input) {
        try {
            String normalized=input.trim();if(!normalized.contains("://")) normalized="https://"+normalized;
            var uri=URI.create(normalized);var host=uri.getHost().toLowerCase(Locale.ROOT);
            if(!java.util.Set.of("jobs.lever.co","jobs.eu.lever.co","boards.greenhouse.io","job-boards.greenhouse.io","jobs.ashbyhq.com").contains(host)) {
                if(!"https".equalsIgnoreCase(uri.getScheme()) || uri.getUserInfo()!=null || (uri.getPort()!=-1 && uri.getPort()!=443) || uri.getQuery()!=null || host.length()>200) throw new IllegalArgumentException();
                String clean=new URI("https",null,host,-1,uri.getPath().isBlank()?"/":uri.getPath(),null,null).toString();
                return new Board(clean,host,false,"WEBSITE");
            }
 
            if(!"https".equalsIgnoreCase(uri.getScheme()) || uri.getUserInfo()!=null || uri.getPort()!=-1 || !uri.getPath().matches("/[a-zA-Z0-9_-]+/?")) throw new IllegalArgumentException();
            String provider=switch(host) {
                case "jobs.lever.co","jobs.eu.lever.co" -> "LEVER";
                case "boards.greenhouse.io","job-boards.greenhouse.io" -> "GREENHOUSE";
                case "jobs.ashbyhq.com" -> "ASHBY";
                default -> throw new IllegalArgumentException();
            };
            if(provider.equals("GREENHOUSE")) host="job-boards.greenhouse.io";
            String slug=uri.getPath().replace("/","");
            return new Board("https://"+host+"/"+slug,slug,host.equals("jobs.eu.lever.co"),provider);
        } catch(Exception e) { throw new IllegalArgumentException("Paste a valid public HTTPS company careers link (without query parameters)."); }
    }
    public List<Posting> fetch(String careersUrl) {
        var board=board(careersUrl);
        try {
            var request=HttpRequest.newBuilder(URI.create(endpoint+"/internal/snapshot")).timeout(Duration.ofSeconds(145))
                .header("Content-Type","application/json").header("X-Service-Key",key)
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(Map.of("careersUrl",board.url())))).build();
            var response=http.send(request,HttpResponse.BodyHandlers.ofInputStream());
            byte[] bytes;
            try(var body=response.body()) {
                bytes=body.readNBytes(32_000_001);
                if(response.statusCode()!=200) { String reason="Careers service could not fetch this board (HTTP "+response.statusCode()+")."; try {reason=mapper.readTree(bytes).path("error").asText(reason);}catch(Exception ignored){} throw new IllegalStateException(reason); }
            }
            if(bytes.length>32_000_000) throw new IllegalStateException("Company feed exceeds import limit");
            var snapshot=mapper.readValue(bytes,Snapshot.class);
            if(snapshot.postings()==null || snapshot.postings().size()>5000) throw new IllegalStateException("Invalid careers service snapshot");
            return snapshot.postings();
        } catch(InterruptedException e) { Thread.currentThread().interrupt();throw new IllegalStateException("Careers check interrupted"); }
        catch(java.io.IOException e) { throw new IllegalStateException("Careers service is unavailable. Your watch is saved; retry later."); }
    }
}
