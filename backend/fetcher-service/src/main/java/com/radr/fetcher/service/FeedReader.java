package com.radr.fetcher.service;
import com.radr.fetcher.source.BoardAddress;
import com.radr.fetcher.source.FeedHttp;
import com.radr.fetcher.source.WebsiteSource;


import com.fasterxml.jackson.databind.JsonNode;
import java.time.*;
import java.net.URI;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

@Service
public class FeedReader {
    public record Posting(String id,String role,String url,String location,String description,String employmentType,String department,Instant publishedAt,Instant deadline) {}
    public record Snapshot(String provider,String company,String boardUrl,List<Posting> postings) {}
    private final FeedHttp http;
    private final WebsiteSource websites;
    public FeedReader(FeedHttp http) { this(http,new WebsiteSource(new com.radr.fetcher.source.PublicPageHttp(),new com.fasterxml.jackson.databind.ObjectMapper())); }
    @org.springframework.beans.factory.annotation.Autowired
    public FeedReader(FeedHttp http,WebsiteSource websites) { this.http=http;this.websites=websites; }
    public Snapshot fetch(String input) {
        var board=BoardAddress.parse(input);var end=Instant.now().plusSeconds(45);var result=new ArrayList<Posting>();
        if(board.provider().equals("WEBSITE")) {
            var snapshot=websites.fetch(board.url(),Instant.now().plusSeconds(120));
            var normalized=snapshot.postings().stream().map(p->{
                if(p.id().length()>255 || !validUrl(p.url()) || p.url().length()>2000 || p.role().isBlank()) throw new IllegalStateException("Website returned an invalid job listing.");
                return new Posting(p.id(),clip(p.role(),200),p.url(),clip(p.location(),200),clip(p.description(),30000),clip(p.employmentType(),200),clip(p.department(),200),p.publishedAt(),p.deadline());
            }).toList();
            return new Snapshot(snapshot.provider(),snapshot.company(),snapshot.boardUrl(),normalized);
        }
        if(board.provider().equals("LEVER")) {
            boolean complete=false;
            for(int skip=0;skip<5000;skip+=200) {
                var json=http.get("https://"+(board.eu()?"api.eu.lever.co":"api.lever.co")+"/v0/postings/"+board.slug()+"?mode=json&limit=200&skip="+skip,end);
                if(!json.isArray()) throw new IllegalStateException("Invalid Lever jobs response");
                result.addAll(normalize(board.provider(),json));
                if(json.size()<200) { complete=true;break; }
            }
            if(!complete) throw new IllegalStateException("Board exceeds the 5,000-job import limit");
        } else {
            String endpoint=board.provider().equals("GREENHOUSE")?
                "https://boards-api.greenhouse.io/v1/boards/"+board.slug()+"/jobs?content=true":
                "https://api.ashbyhq.com/posting-api/job-board/"+board.slug();
            var json=http.get(endpoint,end);var rows=json.path("jobs");
            if(!rows.isArray()) throw new IllegalStateException("Invalid provider jobs response");
            result.addAll(normalize(board.provider(),rows));
            if(board.provider().equals("GREENHOUSE") && json.path("meta").has("total") && json.path("meta").path("total").asInt()!=rows.size())
                throw new IllegalStateException("Incomplete Greenhouse snapshot");
        }
        if(result.size()>5000) throw new IllegalStateException("Board exceeds the 5,000-job import limit");
        var ids=new HashSet<String>();long size=0;
        for(var posting:result) {
            if(!ids.add(posting.id())) throw new IllegalStateException("Repeated provider IDs; snapshot rejected");
            size+=posting.description().length();
        }
        if(size>20_000_000) throw new IllegalStateException("Normalized board exceeds import size limit");
        return new Snapshot(board.provider(),board.slug(),board.url(),result);
    }
    public static List<Posting> normalize(String provider,JsonNode rows) {
        var result=new ArrayList<Posting>();
        for(var item:rows) {
            if(provider.equals("ASHBY") && item.has("isListed") && !item.path("isListed").asBoolean()) continue;
            String id=item.path("id").asText("");String role;String url;String location;String description;String type;String department;String published;
            switch(provider) {
                case "LEVER" -> {
                    role=item.path("text").asText("");url=item.path("hostedUrl").asText("");location=item.path("categories").path("location").asText("");
                    description=item.path("descriptionPlain").asText("");type=item.path("categories").path("commitment").asText("");department=item.path("categories").path("team").asText("");published="";
                    if(item.path("lists").isArray()) for(var list:item.path("lists")) description+="\n\n"+list.path("text").asText("")+"\n"+plain(list.path("content").asText(""));
                    description+="\n"+item.path("additionalPlain").asText("");
                }
                case "GREENHOUSE" -> {
                    role=item.path("title").asText("");url=item.path("absolute_url").asText("");location=item.path("location").path("name").asText("");
                    description=plain(item.path("content").asText(""));type="";department=item.path("departments").path(0).path("name").asText("");published=item.path("first_published").asText("");
                }
                case "ASHBY" -> {
                    role=item.path("title").asText("");url=item.path("jobUrl").asText("");location=item.path("location").asText("");
                    description=item.path("descriptionPlain").asText("");type=item.path("employmentType").asText("");department=item.path("department").asText("");published=item.path("publishedAt").asText("");
                    if(id.isBlank()) id=hash(url);
                }
                default -> throw new IllegalArgumentException("Unsupported career provider");
            }
            if(id.isBlank() || id.length()>255 || role.isBlank() || !validUrl(url) || url.length()>2000) throw new IllegalStateException("Malformed provider job; snapshot rejected");
            String closing=item.path("application_deadline").asText(item.path("validThrough").asText(""));
            result.add(new Posting(id,clip(role,200),url,clip(location,200),clip(description.trim(),30000),clip(type,200),clip(department,200),instant(published),instant(closing)));
        }
        return result;
    }
    static String plain(String html) { return HtmlUtils.htmlUnescape(HtmlUtils.htmlUnescape(html)).replaceAll("<[^>]*>","\n").replaceAll("[\\t ]+"," ").replaceAll("\\n{3,}","\n\n").trim(); }
    static boolean validUrl(String url) { try {var uri=URI.create(url);return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost()!=null && uri.getUserInfo()==null;}catch(Exception e){return false;} }
    static String clip(String text,int max) { return text.substring(0,Math.min(text.length(),max)); }
    static Instant instant(String value) {try{return OffsetDateTime.parse(value).toInstant();}catch(Exception e){return null;} }
    static String hash(String value) {try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);} }
}
