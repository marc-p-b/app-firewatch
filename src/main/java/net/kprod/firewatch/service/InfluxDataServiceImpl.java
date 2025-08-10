package net.kprod.firewatch.service;

import com.influxdb.client.InfluxDBClient;
import com.influxdb.client.InfluxDBClientFactory;
import com.influxdb.client.WriteApi;
import com.influxdb.client.write.Point;
import com.influxdb.query.FluxTable;
import net.kprod.firewatch.data.LiveStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;

import javax.annotation.PostConstruct;
import java.util.List;

@Service
public class InfluxDataServiceImpl implements InfluxDataService {
    private Logger LOG = LoggerFactory.getLogger(InfluxDataService.class);

    @Value("${firewatch.influxdb.enable}")
    private boolean influxEnabled;

    @Value("${firewatch.influxdb.url}")
    private String influxUrl;

    @Value("${firewatch.influxdb.org}")
    private String influxOrg;

    @Value("${firewatch.influxdb.bucket}")
    private String influxBucket;

    @Value("${firewatch.influxdb.token}")
    private String influxToken;

    @Value("${firewatch.influxdb.server_start_wait}")
    private int influxWaitSecs;

    @Value("${firewatch.influxdb.range_last_status}")
    private String rangeLastStatus;

    private InfluxDBClient client;

    @PostConstruct
    public void init() {
        if(influxEnabled == false) {
            LOG.info("Influx is disabled");
            return;
        }
        LOG.info("Wait {} secs for influx server to start up (url {})", influxWaitSecs, influxUrl);
        //TODO check service better than wait
        try {
            Thread.sleep(influxWaitSecs * 1000);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
        client = InfluxDBClientFactory.create(influxUrl, influxToken.toCharArray(), influxOrg);
    }

    public void write(Point point) {
        try (WriteApi writeApi = client.getWriteApi()) {
            writeApi.writePoint(influxBucket, influxOrg, point);
        }
    }

    @Override
    public LiveStatus lastLiveStatus(String siteName) {
        String fluxQ="from(bucket: \"" +influxBucket + "\")" +
                "  |> range(start: -" + rangeLastStatus + ") " +
                "  |> filter(fn: (r) => r[\"_field\"] == \"live_status\")" +
                "  |> filter(fn: (r) => r[\"_measurement\"] == \"site\")" +
                "  |> filter(fn: (r) => r[\"name\"] == \"" + siteName + "\")" +
                "  |> last()";

        List<FluxTable> list = client.getQueryApi().query(fluxQ);
        if(list.size() != 1) {
            return LiveStatus.unknown;
        }
        FluxTable ft = list.get(0);
        if(ft.getRecords().size() != 1) {
            return LiveStatus.unknown;
        }

        String value = (String) ft.getRecords().get(0).getValueByKey("_value");
        return LiveStatus.valueOf(value);
    }

}
