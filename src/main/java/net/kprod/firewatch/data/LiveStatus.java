package net.kprod.firewatch.data;

public enum LiveStatus {
    up(0),
    down(1),
    unknown(-1);

    private int metric;

    LiveStatus(int metric) {
        this.metric = metric;
    }

    public int getMetric() {
        return metric;
    }
}
