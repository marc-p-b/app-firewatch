package net.kprod.firewatch.data;

public enum WatchStatus {
    ok(0),
    ko(1),
    ok_bad_content(2),
    boot(-1);

    private int metric;

    WatchStatus(int metric) {
        this.metric = metric;
    }

    public int getMetric() {
        return metric;
    }
}
