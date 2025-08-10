package net.kprod.firewatch.service;

import com.influxdb.client.write.Point;
import net.kprod.firewatch.data.LiveStatus;
import net.kprod.firewatch.data.WatchStatus;

public interface InfluxDataService {
    void write(Point data);
    LiveStatus lastLiveStatus(String siteName);
}
