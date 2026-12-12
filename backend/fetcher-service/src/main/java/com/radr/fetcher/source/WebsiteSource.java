package com.radr.fetcher.source;

import com.fasterxml.jackson.databind.*;
import com.radr.fetcher.service.FeedReader;
import com.radr.fetcher.service.FeedReader.Posting;
import java.net.URI;
import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;
import java.util.concurrent.*;
import org.jsoup.Jsoup;
import org.springframework.stereotype.Component;

@Component
public class WebsiteSource {
    private final PublicPageHttp http;
    private final ObjectMapper mapper;
    public WebsiteSource(PublicPageHttp http,ObjectMapper mapper) {this.http=http;this.mapper=mapper;}
    public FeedReader.Snapshot fetch(String url,Instant end) {
        var uri=PublicPageHttp.validate(url);
        if(uri.getHost().endsWith(".myworkdayjobs.com")) return workday(url,end);
        String html=http.get(url,end);
        var doc=Jsoup.parse(html,url);
        // Discover the actual ATS board from official page links, embeds or script configuration.
        var ats=Pattern.compile("https://(?:jobs\\.(?:eu\\.)?lever\\.co|(?:boards|job-boards)\\.greenhouse\\.io|jobs\\.ashbyhq\\.com)/[A-Za-z0-9_-]+/?").matcher(html.replace("\\/","/"));
        if(ats.find()) return new FeedReader(new FeedHttp(mapper),this).fetch(ats.group());
        if(html.contains("phApp.ddo")) {
            String search=uri.resolve(uri.getPath().replaceAll("/[^/]*$", "/search-results")).toString();
            String first=http.get(search+"?from=0&s=1",end);
            JsonNode feed=phenom(first);int total=feed.path("totalHits").asInt(-1);var rows=feed.path("data").path("jobs");
            if(total<0 || !rows.isArray() || total>5000) throw new IllegalStateException("Careers site returned an invalid or oversized listing.");
            // Relevance-ranked pages overlap and can skip jobs. The public search API allows
            // larger batches; overlap those batches and verify coverage against totalHits.
            var all=new LinkedHashMap<String,Posting>();
            phenomJobs(rows,uri).forEach(p->all.put(p.id(),p));
            var pool=Executors.newFixedThreadPool(4);
            try {
                String[] path=uri.getPath().split("/");
                String country=path.length>2?path[1]:"global";
                String language=path.length>2?path[2]:"en";
                String endpoint=uri.resolve("/widgets").toString();
                var tasks=new ArrayList<Callable<List<Posting>>>();
                for(int offset=0;offset<total;offset+=100) {
                    final int from=offset;
                    tasks.add(()->{
                        String body=mapper.writeValueAsString(Map.of("lang",language+"_"+country,"country",country,
                            "deviceType","desktop","ddoKey","refineSearch","from",from,"size",500,"jobs",true,"counts",true,"keywords",""));
                        JsonNode page=mapper.readTree(http.request(endpoint,body,end)).path("refineSearch");
                        if(page.path("totalHits").asInt(-1)!=total || !page.path("data").path("jobs").isArray())
                            throw new IllegalStateException("Careers results changed during import.");
                        return phenomJobs(page.path("data").path("jobs"),uri);
                    });
                }
                for(var future:pool.invokeAll(tasks,Math.max(1,java.time.Duration.between(Instant.now(),end).toSeconds()),TimeUnit.SECONDS))
                    future.get().forEach(p->all.put(p.id(),p));
            } catch(Exception e) {if(e instanceof InterruptedException) Thread.currentThread().interrupt();throw new IllegalStateException("Could not fetch all careers result pages. Existing jobs are preserved; retry later.");}
            finally {pool.shutdownNow();}
            if(all.size()!=total) throw new IllegalStateException("Careers pagination was incomplete (expected "+total+", received "+all.size()+"). Please retry.");
            return new FeedReader.Snapshot("WEBSITE",uri.getHost(),url,new ArrayList<>(all.values()));
        }
        var jobs=new LinkedHashMap<String,Posting>();
        extract(html,url,jobs);
        var links=new LinkedHashSet<String>();
        for(var a:doc.select("a[href]")) {
            String href=a.absUrl("href");
            try {var target=URI.create(href);if(uri.getHost().equalsIgnoreCase(target.getHost()) && target.getPath().matches("(?i).*(?:jobs?|careers?|positions?|vacanc)[/\\-].*")) links.add(href.split("#")[0]);}catch(Exception ignored){}
        }
        if(links.size()>60) throw new IllegalStateException("This site's listings need a dedicated adapter; too many pages to verify safely.");
        for(String link:links) {if(!link.equals(url)) extract(http.get(link,end),link,jobs);}
        if(jobs.isEmpty()) throw new IllegalStateException("No readable job listings found. This site may require JavaScript, login or block automated access. Try its direct job-board URL.");
        return new FeedReader.Snapshot("WEBSITE",uri.getHost(),url,new ArrayList<>(jobs.values()));
    }
    private JsonNode phenom(String html) {
        var match=Pattern.compile("phApp\\.ddo\\s*=\\s*(\\{.*?\\});\\s*phApp\\.experimentData",Pattern.DOTALL).matcher(html);
        try {if(match.find()) return mapper.readTree(match.group(1)).path("eagerLoadRefineSearch");}catch(Exception ignored){}
        throw new IllegalStateException("Careers site changed its listing format.");
    }
    private List<Posting> phenomJobs(JsonNode rows,URI base) {
        var list=new ArrayList<Posting>();
        for(var row:rows) {
            String id=row.path("jobId").asText();String title=row.path("title").asText();
            String link=row.path("applyUrl").asText();
            if(link.isBlank()) link=base.resolve("/global/en/job/"+row.path("jobSeqNo").asText()+"/"+title.replaceAll("[^A-Za-z0-9]+","-")).toString();
            if(id.isBlank() || title.isBlank()) throw new IllegalStateException("Invalid careers listing.");
            list.add(new Posting(id,title,link,row.path("location").asText(),row.path("descriptionTeaser").asText(),row.path("type").asText(),row.path("department").asText(),null,null));
        }
        return list;
    }
    private FeedReader.Snapshot workday(String url,Instant end) {
        URI uri=URI.create(url);String[] parts=uri.getPath().split("/");String site=Arrays.stream(parts).filter(p->!p.isBlank() && !p.matches("[a-z]{2}-[A-Z]{2}")).findFirst().orElseThrow(()->new IllegalArgumentException("Use the Workday company board URL."));
        String tenant=uri.getHost().split("\\.")[0];String endpoint="https://"+uri.getHost()+"/wday/cxs/"+tenant+"/"+site+"/jobs";
        var list=new ArrayList<Posting>();int total=-1;
        try {
            for(int offset=0;total<0 || offset<total;offset+=20) {
                if(offset>0) {
                    try {Thread.sleep(750);}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException("Workday import interrupted.");}
                }
                JsonNode json=mapper.readTree(http.request(endpoint,"{\"appliedFacets\":{},\"limit\":20,\"offset\":"+offset+",\"searchText\":\"\"}",end));
                total=json.path("total").asInt(-1);var rows=json.path("jobPostings");
                if(total<0 || total>5000 || !rows.isArray() || (rows.isEmpty() && offset<total)) throw new IllegalStateException("Incomplete Workday listing.");
                for(var row:rows) {String p=row.path("externalPath").asText();if(p.isBlank()) throw new IllegalStateException("Invalid Workday job.");list.add(new Posting(p,row.path("title").asText(),"https://"+uri.getHost()+"/en-US/"+site+p,row.path("locationsText").asText(),"",row.path("timeType").asText(),"",null,null));}
            }
        }catch(java.io.IOException e){throw new IllegalStateException("Invalid Workday response.");}
        if(list.size()!=total || list.stream().map(Posting::id).distinct().count()!=total) throw new IllegalStateException("Workday pagination changed; retry later.");
        return new FeedReader.Snapshot("WEBSITE",tenant,url,list);
    }
    public void extract(String html,String url,Map<String,Posting> jobs) {
        for(var script:Jsoup.parse(html,url).select("script[type=application/ld+json]")) {
            try {walk(mapper.readTree(script.data()),url,jobs);}catch(java.io.IOException ignored){}
        }
    }
    private void walk(JsonNode node,String page,Map<String,Posting> jobs) {
        if(node.isArray()) {node.forEach(n->walk(n,page,jobs));return;}
        if(!node.isObject()) return;
        if(node.path("@type").toString().contains("JobPosting")) {
            String title=node.path("title").asText();String url=URI.create(page).resolve(node.path("url").asText(page)).toString();
            if(!title.isBlank() && url.startsWith("https://")) {
                var address=node.path("jobLocation");if(address.isArray()) address=address.path(0);address=address.path("address");
                String location=address.path("addressLocality").asText()+" "+address.path("addressCountry").asText();
                Instant deadline=null;try {deadline=java.time.OffsetDateTime.parse(node.path("validThrough").asText()).toInstant();}catch(Exception ignored){}
                String id=node.path("identifier").path("value").asText(url);
                if(id.length()>255) id=UUID.nameUUIDFromBytes(url.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
                jobs.put(id,new Posting(id,title.substring(0,Math.min(200,title.length())),url,location.trim(),Jsoup.parse(node.path("description").asText()).text(),node.path("employmentType").asText(),"",null,deadline));
            }
        }
        node.elements().forEachRemaining(n->{if(n.isContainerNode()) walk(n,page,jobs);});
    }
}
