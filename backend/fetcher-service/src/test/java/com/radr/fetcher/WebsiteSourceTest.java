package com.radr.fetcher;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.radr.fetcher.source.*;
import com.radr.fetcher.service.FeedReader.Posting;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WebsiteSourceTest {
    @Test void importsPublicSearchInsteadOfRateLimitedWorkdayAndDeduplicates() {
        var http=mock(PublicPageHttp.class);
        String row="{\"jobId\":\"one\",\"title\":\"Engineer\",\"applyUrl\":\"https://acme.wd5.myworkdayjobs.com/Careers/job/one/apply\"}";
        String feed="{\"totalHits\":1,\"data\":{\"jobs\":["+row+"]}}";
        when(http.get(anyString(),any())).thenReturn("phApp.ddo = {\"eagerLoadRefineSearch\":"+feed+"}; phApp.experimentData = {};");
        when(http.request(eq("https://example.com/widgets"),anyString(),any())).thenReturn("{\"refineSearch\":"+feed+"}");
        var snapshot=new WebsiteSource(http,new ObjectMapper()).fetch("https://example.com/global/en/home",Instant.now().plusSeconds(10));
        assertEquals(1,snapshot.postings().size());
        assertEquals("https://acme.wd5.myworkdayjobs.com/Careers/job/one/apply",snapshot.postings().getFirst().url());
        verify(http).request(eq("https://example.com/widgets"),contains("\"size\":500"),any());
    }
    @Test void overlappingApiBatchesMustCoverEveryReportedJob() throws Exception {
        var http=mock(PublicPageHttp.class);
        var mapper=new ObjectMapper();
        var rows=mapper.createArrayNode();
        for(int i=0;i<101;i++) rows.addObject().put("jobId","job-"+i).put("title","Engineer "+i).put("applyUrl","https://example.com/jobs/"+i);
        var first=mapper.createObjectNode().put("totalHits",101);
        first.putObject("data").set("jobs",mapper.createArrayNode().add(rows.get(0)));
        when(http.get(anyString(),any())).thenReturn("phApp.ddo = {\"eagerLoadRefineSearch\":"+first+"}; phApp.experimentData = {};");
        when(http.request(eq("https://example.com/widgets"),anyString(),any())).thenAnswer(call->{
            int offset=mapper.readTree((String)call.getArgument(1)).path("from").asInt();
            var page=mapper.createObjectNode().put("totalHits",101);
            var batch=mapper.createArrayNode();
            for(int i=offset==0?0:50;i<(offset==0?100:101);i++) batch.add(rows.get(i));
            page.putObject("data").set("jobs",batch);
            return mapper.createObjectNode().set("refineSearch",page).toString();
        });
        var snapshot=new WebsiteSource(http,mapper).fetch("https://example.com/global/en/home",Instant.now().plusSeconds(10));
        assertEquals(101,snapshot.postings().size());
        assertEquals(101,snapshot.postings().stream().map(Posting::id).distinct().count());
        verify(http,times(2)).request(eq("https://example.com/widgets"),anyString(),any());
    }
    @Test void rejectsPrivateAndUnsafeDestinations() {
        for(String url:List.of("https://127.0.0.1/jobs","https://169.254.169.254/latest","https://10.0.0.1/jobs","https://[::1]/jobs","http://example.com/jobs","https://user@example.com/jobs"))
            assertThrows(IllegalArgumentException.class,()->PublicPageHttp.validate(url));
    }
    @Test void extractsNestedStructuredJobsAndExplicitDeadline() {
        var source=new WebsiteSource(mock(PublicPageHttp.class),new ObjectMapper());
        var jobs=new LinkedHashMap<String,Posting>();
        source.extract("""
            <script type="application/ld+json">{"@graph":[{"@type":"JobPosting","title":"Java Engineer","url":"/jobs/123","identifier":{"value":"123"},"description":"<p>Build APIs</p>","validThrough":"2027-01-01T00:00:00Z","jobLocation":{"address":{"addressLocality":"Delhi","addressCountry":"India"}}}]}</script>
            ""","https://example.com/careers",jobs);
        assertEquals(1,jobs.size());var job=jobs.get("123");
        assertEquals("https://example.com/jobs/123",job.url());assertEquals("Build APIs",job.description());assertNotNull(job.deadline());
    }
    @Test void failedPaginationCannotReturnPartialBaseline() {
        var http=mock(PublicPageHttp.class);
        when(http.get(anyString(),any())).thenReturn("phApp.ddo = {\"eagerLoadRefineSearch\":{\"totalHits\":2,\"data\":{\"jobs\":[{\"jobId\":\"one\",\"title\":\"Engineer\",\"applyUrl\":\"https://example.com/jobs/one\"}]}}}; phApp.experimentData = {};");
        when(http.request(anyString(),anyString(),any())).thenReturn("{\"refineSearch\":{\"totalHits\":2,\"data\":{\"jobs\":[{\"jobId\":\"one\",\"title\":\"Engineer\",\"applyUrl\":\"https://example.com/jobs/one\"}]}}}");
        var source=new WebsiteSource(http,new ObjectMapper());
        assertThrows(IllegalStateException.class,()->source.fetch("https://example.com/search-results",Instant.now().plusSeconds(10)));
    }
}
