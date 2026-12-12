package com.radr.fetcher;
import com.radr.common.config.ServiceKeyFilter;



import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
@SpringBootApplication
@Import(ServiceKeyFilter.class)
public class CareersApplication {
    public static void main(String[] args) { SpringApplication.run(CareersApplication.class,args); }
}
