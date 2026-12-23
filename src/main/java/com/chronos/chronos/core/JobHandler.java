package com.chronos.chronos.core;

public interface JobHandler {
    String queue();
    void handle(Job job) throws Exception;
}
