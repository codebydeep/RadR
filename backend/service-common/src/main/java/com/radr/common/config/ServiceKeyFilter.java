package com.radr.common.config;


import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.beans.factory.annotation.Value;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Internal APIs are never user endpoints. Configure a 32+ character shared service key. */
public class ServiceKeyFilter extends OncePerRequestFilter {
    private final byte[] key;
    public ServiceKeyFilter(@Value("${radr.service-key}") String key) {
        if(key.length()<32) throw new IllegalStateException("SERVICE_API_KEY must contain at least 32 characters");
        this.key=key.getBytes(StandardCharsets.UTF_8);
    }
    @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain) throws ServletException,IOException {
        if(req.getMethod().equals("GET") && req.getRequestURI().equals("/actuator/health")) { chain.doFilter(req,res);return; }
        String candidate=req.getHeader("X-Service-Key");
        if(candidate==null || !MessageDigest.isEqual(key,candidate.getBytes(StandardCharsets.UTF_8))) { res.setStatus(401);return; }
        chain.doFilter(req,res);
    }
}

