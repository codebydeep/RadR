package com.radr.fetcher.source;

import java.net.*;
import java.net.http.*;
import java.time.*;
import org.springframework.stereotype.Component;

/** Every redirect is checked before connecting; custom URLs must target public HTTPS hosts. */
@Component
public class PublicPageHttp {
    private final HttpClient client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build();
    public static URI validate(String url) {
        try {
            URI uri=URI.create(url);
            if(!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost()==null || uri.getUserInfo()!=null || (uri.getPort()!=-1 && uri.getPort()!=443)) throw new IllegalArgumentException();
            for(InetAddress a:InetAddress.getAllByName(uri.getHost())) {
                byte[] b=a.getAddress();
                if(a.isAnyLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress() || a.isSiteLocalAddress() || a.isMulticastAddress() || (b.length==4 && ((b[0]&255)==0 || ((b[0]&255)==100 && (b[1]&255)>=64 && (b[1]&255)<=127) || (b[0]&255)>=224)) || (b.length==16 && (b[0]&254)==252)) throw new IllegalArgumentException();
            }
            return uri;
        } catch(Exception e) { throw new IllegalArgumentException("Enter a public HTTPS careers URL. Local or private addresses are not supported."); }
    }
    public String get(String url, Instant deadline) { return request(url,null,deadline); }
    public String request(String url,String json,Instant deadline) {
        try {
            for(int redirects=0;redirects<5;redirects++) {
                URI uri=validate(url);
                long seconds=Math.min(20,Duration.between(Instant.now(),deadline).toSeconds());
                if(seconds<1) throw new IllegalStateException("Careers import timed out; retry later.");
                var builder=HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(seconds)).header("User-Agent","RadR/1.0 (careers job tracker)").header("Accept","text/html,application/json");
                if(json!=null) builder.header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(json)); else builder.GET();
                var response=client.send(builder.build(),HttpResponse.BodyHandlers.ofInputStream());
                try(var body=response.body()) {
                    if(response.statusCode()==429) {
                        long pause=20;
                        try {pause=Long.parseLong(response.headers().firstValue("Retry-After").orElse("20"));}catch(NumberFormatException ignored){}
                        pause=Math.max(1,Math.min(60,pause));
                        if(redirects>=2 || Instant.now().plusSeconds(pause+2).isAfter(deadline)) throw new IllegalStateException(uri.getHost()+" is rate limiting requests (HTTP 429). Wait a few minutes, then use Check now.");
                        Thread.sleep(pause*1000);continue;
                    }
                    if(response.statusCode()>=300 && response.statusCode()<400) {url=uri.resolve(response.headers().firstValue("Location").orElseThrow()).toString();continue;}
                    if(response.statusCode()!=200) throw new IllegalStateException("Careers website returned HTTP "+response.statusCode()+". It may block automated access.");
                    byte[] bytes=body.readNBytes(8_000_001);
                    if(bytes.length>8_000_000) throw new IllegalStateException("Careers page exceeds the download limit.");
                    return new String(bytes,java.nio.charset.StandardCharsets.UTF_8);
                }
            }
            throw new IllegalStateException("Too many careers page redirects.");
        } catch(InterruptedException e) {Thread.currentThread().interrupt();throw new IllegalStateException("Careers fetch interrupted.");}
        catch(java.io.IOException e) {throw new IllegalStateException("Cannot reach the careers website; retry later.");}
    }
}
