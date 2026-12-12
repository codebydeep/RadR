package com.radr.notification;
import com.radr.common.config.ServiceKeyFilter;



import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.context.annotation.Import;
@SpringBootApplication
@EnableScheduling
@Import(ServiceKeyFilter.class)
public class NotificationApplication {
    public static void main(String[] args) { SpringApplication.run(NotificationApplication.class,args); }
}
