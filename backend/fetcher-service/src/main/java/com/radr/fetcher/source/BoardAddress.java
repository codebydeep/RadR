package com.radr.fetcher.source;



import java.net.URI;
import java.util.Locale;

public record BoardAddress(String url,String slug,String provider,boolean eu) {
    public static BoardAddress parse(String value) {
        try {
            if(!value.contains("://")) value="https://"+value;
            var uri=URI.create(value.trim());String host=uri.getHost().toLowerCase(Locale.ROOT);
            if(!java.util.Set.of("jobs.lever.co","jobs.eu.lever.co","boards.greenhouse.io","job-boards.greenhouse.io","jobs.ashbyhq.com").contains(host)) {
                if(!"https".equalsIgnoreCase(uri.getScheme()) || uri.getUserInfo()!=null || (uri.getPort()!=-1 && uri.getPort()!=443) || uri.getQuery()!=null || host.length()>200) throw new IllegalArgumentException();
                String clean=new URI("https",null,host,-1,uri.getPath().isBlank()?"/":uri.getPath(),null,null).toString();
                return new BoardAddress(clean,host,"WEBSITE",false);
            }
 
            if(!uri.getScheme().equalsIgnoreCase("https") || uri.getUserInfo()!=null || uri.getPort()!=-1 || !uri.getPath().matches("/[A-Za-z0-9_-]+/?")) throw new IllegalArgumentException();
            String provider=switch(host) {
                case "jobs.lever.co","jobs.eu.lever.co" -> "LEVER";
                case "boards.greenhouse.io","job-boards.greenhouse.io" -> "GREENHOUSE";
                case "jobs.ashbyhq.com" -> "ASHBY";
                default -> throw new IllegalArgumentException();
            };
            if(provider.equals("GREENHOUSE")) host="job-boards.greenhouse.io";
            var slug=uri.getPath().replace("/","");
            return new BoardAddress("https://"+host+"/"+slug,slug,provider,host.equals("jobs.eu.lever.co"));
        } catch(Exception e) { throw new IllegalArgumentException("Use a valid public HTTPS company careers URL"); }
    }
}
