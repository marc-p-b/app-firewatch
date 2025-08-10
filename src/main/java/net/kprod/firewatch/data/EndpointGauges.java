package net.kprod.firewatch.data;

import java.util.concurrent.atomic.AtomicInteger;

public class EndpointGauges {
    private AtomicInteger aiLiveStatus;
    private AtomicInteger aiWatchStatus;
    private AtomicInteger aiResponseTime;
    private AtomicInteger aiHttpStatus;

    public EndpointGauges() {
        this.aiLiveStatus = new AtomicInteger(0);
        this.aiWatchStatus = new AtomicInteger(0);
        this.aiResponseTime = new AtomicInteger(0);
        this.aiHttpStatus = new AtomicInteger(0);
    }

    public AtomicInteger getAiLiveStatus() {
        return aiLiveStatus;
    }

    public AtomicInteger getAiWatchStatus() {
        return aiWatchStatus;
    }

    public AtomicInteger getAiResponseTime() {
        return aiResponseTime;
    }

    public AtomicInteger getAiHttpStatus() {
        return aiHttpStatus;
    }

    public EndpointGauges setLiveStatus(LiveStatus liveStatus) {
        aiHttpStatus.set(liveStatus.getMetric());
        return this;
    }

    public EndpointGauges setWatchStatus(WatchStatus watchStatus) {
        aiWatchStatus.set(watchStatus.getMetric());
        return this;
    }

    public EndpointGauges setResponseTime(int responseTime) {
        aiResponseTime.set(responseTime);
        return this;
    }

    public EndpointGauges setHttpStatus(int httpStatus) {
        aiHttpStatus.set(httpStatus);
        return this;
    }
}