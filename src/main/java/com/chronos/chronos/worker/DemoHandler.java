package com.chronos.chronos.worker;

import com.chronos.chronos.core.Job;
import com.chronos.chronos.core.JobHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class DemoHandler implements JobHandler {
    private static final Logger log = LoggerFactory.getLogger(DemoHandler.class);

    @Override public String queue() { return "default"; }

    @Override
    public void handle(Job job) throws Exception {
        log.info("Processing job {} payload={}", job.id(), job.payload());
        Thread.sleep(500);
        if (job.payload().contains("\"fail\"")) throw new IllegalStateException("requested failure");
    }
}