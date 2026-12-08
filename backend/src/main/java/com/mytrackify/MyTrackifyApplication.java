package com.mytrackify;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableAsync       // search index sync runs off the request thread
@EnableScheduling  // weekly digest, search re-index, SSE heartbeats
public class MyTrackifyApplication {
    public static void main(String[] args) {
        SpringApplication.run(MyTrackifyApplication.class, args);
    }
}
