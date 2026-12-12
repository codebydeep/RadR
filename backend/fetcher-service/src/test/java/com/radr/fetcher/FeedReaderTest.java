package com.radr.fetcher;
import com.radr.fetcher.service.FeedReader;
import com.radr.fetcher.source.BoardAddress;
import com.radr.fetcher.source.FeedHttp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FeedReaderTest {
    final ObjectMapper mapper=new ObjectMapper();
    @Test void detectsSupportedBoardsAndCustomWebsites() {
        assertEquals("LEVER",BoardAddress.parse("jobs.lever.co/acme").provider());
        assertTrue(BoardAddress.parse("https://jobs.eu.lever.co/acme").eu());
        assertEquals("https://job-boards.greenhouse.io/acme",BoardAddress.parse("https://boards.greenhouse.io/acme/").url());
        assertEquals("ASHBY",BoardAddress.parse("https://jobs.ashbyhq.com/acme").provider());
        assertEquals("WEBSITE",BoardAddress.parse("https://careers.cisco.com/global/en/home").provider());
        for(String url:new String[]{"http://example.com/company","https://jobs.lever.co:443/acme","https://jobs.lever.co/acme/job","https://user@jobs.lever.co/acme"})
            assertThrows(IllegalArgumentException.class,()->BoardAddress.parse(url));
    }
    @Test void importsLeverDetailsWithoutGuessingDeadline() throws Exception {
        var rows=mapper.readTree("[{\"id\":\"one\",\"text\":\"Engineer\",\"hostedUrl\":\"https://jobs.lever.co/acme/one\",\"descriptionPlain\":\"Build systems\",\"categories\":{\"location\":\"Remote\",\"commitment\":\"Full-time\",\"team\":\"Platform\"},\"lists\":[{\"text\":\"Requirements\",\"content\":\"<ul><li>Java</li></ul>\"}]}]");
        var posting=FeedReader.normalize("LEVER",rows).getFirst();
        assertEquals("Engineer",posting.role());assertEquals("Remote",posting.location());assertEquals("Platform",posting.department());
        assertTrue(posting.description().contains("Java"));assertNull(posting.deadline());
    }
    @Test void mapsGreenhouseAndAshbyFieldsAndPreservesVerifiedDeadline() throws Exception {
        var greenhouse=mapper.readTree("[{\"id\":123,\"title\":\"Engineer\",\"absolute_url\":\"https://example.com/job\",\"content\":\"&lt;p&gt;Build APIs&lt;/p&gt;\",\"location\":{\"name\":\"London\"},\"application_deadline\":\"2027-01-01T00:00:00Z\"}]");
        var posting=FeedReader.normalize("GREENHOUSE",greenhouse).getFirst();assertEquals("Build APIs",posting.description());assertNotNull(posting.deadline());
        var ashby=mapper.readTree("[{\"title\":\"Developer\",\"jobUrl\":\"https://jobs.ashbyhq.com/acme/one\",\"descriptionPlain\":\"React\",\"employmentType\":\"FullTime\",\"isListed\":true},{\"isListed\":false}]");
        var first=FeedReader.normalize("ASHBY",ashby);var second=FeedReader.normalize("ASHBY",ashby);
        assertEquals(1,first.size());assertEquals(first.getFirst().id(),second.getFirst().id());assertEquals("React",first.getFirst().description());
    }
    @Test void incompleteSnapshotIsRejectedBeforeImport() throws Exception {
        var http=mock(FeedHttp.class);when(http.get(anyString(),any())).thenReturn(mapper.readTree("{\"jobs\":[],\"meta\":{\"total\":1}}"));
        assertThrows(IllegalStateException.class,()->new FeedReader(http).fetch("https://boards.greenhouse.io/acme"));
    }
}
