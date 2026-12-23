package com.chronos.chronos.worker;

import com.chronos.chronos.core.Job;
import com.chronos.chronos.core.JobHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class DemoHandler implements JobHandler {
    private static final Logger log = LoggerFactory.getLogger(DemoHandler.class);
    private static final Pattern SLEEP = Pattern.compile("\"sleepMs\"\\s*:\\s*(\\d+)");

    @Override public String queue() { return "default"; }

    @Override
    public void handle(Job job) throws Exception {
        Matcher m = SLEEP.matcher(job.payload());
        long sleepMs = m.find() ? Long.parseLong(m.group(1)) : 500;
        log.info("Processing job {} ({} ms)", job.id(), sleepMs);
        Thread.sleep(sleepMs);
        if (job.payload().contains("\"fail\"")) throw new IllegalStateException("requested failure");
    }
}