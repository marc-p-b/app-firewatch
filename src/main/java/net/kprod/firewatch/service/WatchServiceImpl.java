package net.kprod.firewatch.service;

import com.influxdb.client.domain.WritePrecision;
import com.influxdb.client.write.Point;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import io.micrometer.core.instrument.Clock;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.Tags;
import io.micrometer.logzio.LogzioConfig;
import io.micrometer.logzio.LogzioMeterRegistry;
import net.kprod.firewatch.data.*;
import net.kprod.firewatch.exc.CheckException;
import net.kprod.firewatch.sched.RunnableTask;
import org.apache.commons.codec.binary.Base64;
import org.jasypt.util.text.BasicTextEncryptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationContext;
import org.springframework.http.*;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.Charset;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class WatchServiceImpl implements WatchService {
    public static final int RESPONSE_TIME_BASE = 1000000;
    public static final String TAG_NAME_ENV = "env";
    public static final String TAG_NAME_APPNAME = "appName";
    public static final String TAG_NAME_ENDPOINT = "endpoint";
    public static final String GAUGE_NAME_RESPONSE_TIME = "response-time";
    public static final String GAUGE_NAME_HTTP_STATUS = "http-status";
    public static final String GAUGE_NAME_LIVE_STATUS = "live-status";
    public static final String GAUGE_NAME_WATCH_STATUS = "watch-status";
    public static final String CLIENT_ID_PARAM_NAME = "client_id";
    public static final String CLIENT_SECRET_PARAM_NAME = "client_secret";
    public static final String GRANT_TYPE_PARAM_NAME = "grant_type";
    public static final String SCOPE_PARAM_NAME = "scope";
    public static final String GRANT_TYPE_VALUE = "client_credentials";
    public static final String SCOPE_VALUE = "any";
    private Logger LOG = LoggerFactory.getLogger(WatchService.class);

    @Autowired
    private ThreadPoolTaskScheduler taskScheduler;

    @Autowired
    private ApplicationContext ctx;

    @Autowired
    private AlertService alertService;

    @Autowired
    private InfluxDataService influxDataService;

    @Value("${firewatch.logzio.metrics.enable}")
    private boolean logzioEnabled;

    @Value("${firewatch.influxdb.enable}")
    private boolean influxEnabled;

    @Autowired
    private ActionService actionService;

    @Value("${jasypt.encryptor.password}")
    private String cryptKey;

    private Map<String, WatchStatus> mapLastWatchStatus = new HashMap<>();

    @Value("${tooling.logzio.metrics.url:https://listener-nl.logz.io:8053}")
    private String url;

    @Value("${firewatch.logzio.metrics.token}")
    private String token;

    @Value("${firewatch.logzio.metrics.step:10s}")
    private Duration step;

    public LogzioConfig getLogzioConfig() {
        LogzioConfig logzioConfig = new LogzioConfig() {
            @Override
            public String get(String key) {
                return null;
            }
            @Override
            public String uri() {
                return url;
            }

            @Override
            public String token() {
                return token;
            }

            @Override
            public Duration step() {
                return step;
            }
        };

        return logzioConfig;
    }

    private LogzioConfig logzioConfig;
    private LogzioMeterRegistry registry;

    private Map<String, EndpointGauges> mapGauges = new HashMap<>();

    @Override
    public void configure() {
        if(logzioEnabled) {
            logzioConfig = getLogzioConfig();
            registry = new LogzioMeterRegistry(logzioConfig, Clock.SYSTEM);
        }
    }

    private ClientHttpRequestFactory getClientHttpRequestFactory(int readTimeout) {
        HttpComponentsClientHttpRequestFactory clientHttpRequestFactory = new HttpComponentsClientHttpRequestFactory();
        //clientHttpRequestFactory.setConnectTimeout(1000);
        //clientHttpRequestFactory.setConnectionRequestTimeout(5000);
        clientHttpRequestFactory.setReadTimeout(readTimeout);
        return clientHttpRequestFactory;
    }

    private String decryptCandidate(String candidateText) {
        BasicTextEncryptor textEncryptor = new BasicTextEncryptor();
        textEncryptor.setPassword(cryptKey);
        Pattern p = Pattern.compile("ENC\\((.+)\\)");
        Matcher m = p.matcher(candidateText);

        if(m.find()) {
            return textEncryptor.decrypt(m.group(1));
        }
        return candidateText;
    }

    @Override
    public void checkUrl(WatchedElement we) {
        if(we.isActive() == false) {
            return;
        }
        int count = we.getRetry();

        //watch status is livestatus + check content
        WatchResult wr = check(we);
        WatchStatus lastWatchStatus = mapLastWatchStatus.get(we.getGaugeMapKey());
        WatchStatus watchStatus = wr.getWatchStatus();

        LOG.info("{} current {}", we.getGaugeMapKey(), wr.getWatchStatus());
        LOG.info("{} last {}", we.getGaugeMapKey(), lastWatchStatus);

        // ---------
        // FIRST TRY
        // ---------
        if (!watchStatus.equals(WatchStatus.ok)) {
            //watchStatus NOT OK

            if(watchStatus.equals(lastWatchStatus)) {
                //No change since last time -> no retry
                count = 0;
                LOG.warn(we.getGaugeMapKey() + " still fails");
            } else {
                LOG.warn(we.getGaugeMapKey() + " failed " + (we.getRetry() > 0 ? "(retries left " + we.getRetry() + ")" : ""));
            }

            // -----------
            // RETRY BLOCK
            // -----------
            while(!watchStatus.equals(WatchStatus.ok) && count > 0) {

                sleep(we.getRetry_delay());
                wr = check(we);
                watchStatus = wr.getWatchStatus();
                count--;
                if(count > 0) {
                    LOG.warn(we.getGaugeMapKey() + " retry #" + (count + 1) + " failed (retries left " + (we.getRetry() - count) + ")");
                } else {
                    LOG.warn(we.getGaugeMapKey() + " retry #" + (count + 1) + " failed");
                }
            }
        }

        // ------------
        // ACTION BLOCK
        // ------------
        if(!watchStatus.equals(WatchStatus.ok)) {
            // NOT OK

            if(watchStatus.equals(lastWatchStatus)) {
                // No change since last time
                LOG.warn(we.getGaugeMapKey() + " is still down");
            } else {
                // first time -> ALERT
                LOG.warn(we.getGaugeMapKey() + " change detected");
                this.sendCheckAlert(we, wr, lastWatchStatus);
                //request restart
                if(we.getDownActionUrl() != null && we.getDownActionUrl().isEmpty() == false) {
                    actionService.requestActionWhenDown(we);
                }

            }
        } else {
            // OK

            if(!lastWatchStatus.equals(WatchStatus.ok)) {
                // last time NOT OK
                LOG.info(we.getGaugeMapKey() + " is up again");
                this.sendCheckAlert(we, wr, lastWatchStatus);
            } else {
                // last time OK -> do nothing
                LOG.info(we.getGaugeMapKey() + " is up");
            }
        }

        // ------------
        // RECORD BLOCK
        // ------------

        // save to influx
        if(influxEnabled) {
            Point point = Point.measurement("site")
                    .addTag("name", we.getGaugeMapKey())
                    .addField("live_status", wr.getLiveStatus().name())
                    .addField("watch_status", wr.getWatchStatus().name())
                    .addField("response_time", wr.getReponseTime())
                    .time(Instant.now().toEpochMilli(), WritePrecision.MS);

            if (wr.getStatus() != null) {
                point.addField("http_status", wr.getStatus().value());
            }
            influxDataService.write(point);
        }

        // update metrics
        if(logzioEnabled) {
            EndpointGauges eg = mapGauges.get(we.getGaugeMapKey())
                    .setLiveStatus(wr.getLiveStatus())
                    .setWatchStatus(wr.getWatchStatus())
                    .setResponseTime(Long.valueOf(wr.getReponseTime()).intValue())
                    .setHttpStatus(wr.getStatus() != null ? wr.getStatus().value() : -1);
        }

        // last status update
        mapLastWatchStatus.put(we.getGaugeMapKey(), watchStatus);
    }


    private void sendCheckAlert(WatchedElement we, WatchResult wr, WatchStatus lastWatchStatus) {
        if(lastWatchStatus.equals(WatchStatus.boot) && wr.getWatchStatus().equals(WatchStatus.ok)) {
            // no alert if boot mode and watchstatus OK
            return;
        }
        alertService.sendCheckAlert(we, wr);
    }

    private void sleep(int interval) {
        try {
            Thread.sleep(interval);
        } catch (InterruptedException interruptedException) {
            interruptedException.printStackTrace();
        }
    }

    class CheckResponse {
        private ResponseEntity<String> res;
        private long duration;

        public CheckResponse(ResponseEntity<String> res, long duration) {
            this.res = res;
            this.duration = duration;
        }

        public ResponseEntity<String> getRes() {
            return res;
        }

        public long getDuration() {
            return duration;
        }
    }

    private WatchResult check(WatchedElement cc) {
        WatchResult watchResult;
        try {
            CheckResponse res = checkTimeout(cc);
            String body = res.getRes().getBody();

            watchResult = new WatchResult()
                    .setStatus(res.getRes().getStatusCode())
                    .setWatchStatus(WatchStatus.ko)
                    .setBodyContentCheck(BodyContentCheck.not_required)
                    .setLiveStatus(LiveStatus.up)
                    .setStatus(res.getRes().getStatusCode())
                    .setReponseTime(res.getDuration() / RESPONSE_TIME_BASE);

            LOG.info(cc.getGaugeMapKey() + " " + res.getRes().getStatusCode() + " in " + (res.getDuration() / RESPONSE_TIME_BASE) + "ms");

            if(cc.getContent() != null && cc.getContent().isEmpty() == false) {
                if(body == null || body.contains(cc.getContent()) == false) {
                    watchResult.setBodyContentCheck(BodyContentCheck.ko);
                    watchResult.setWatchStatus(WatchStatus.ok_bad_content);
                }
                else {
                    watchResult.setBodyContentCheck(BodyContentCheck.ok);
                    watchResult.setWatchStatus(WatchStatus.ok);
                }
            } else {
                watchResult.setBodyContentCheck(BodyContentCheck.not_required);
                watchResult.setWatchStatus(WatchStatus.ok);
            }
        } catch (CheckException e) {
            LOG.warn(cc.getName() + " " + e.getMessage());

            watchResult = new WatchResult()
                    .setWatchStatus(WatchStatus.ko)
                    .setBodyContentCheck(BodyContentCheck.not_required)
                    .setLiveStatus(LiveStatus.down)
                    .setReponseTime(-1);

            if(e.getCause() != null && e.getCause() instanceof Exception) {
                watchResult.setOptException(Optional.of((Exception) e.getCause()));
            } else {
                watchResult.setOptException(Optional.of(e));
            }

            if(e.getCause() instanceof HttpClientErrorException) {
                HttpClientErrorException httpClientErrorException = (HttpClientErrorException) e.getCause();
                watchResult.setStatus(httpClientErrorException.getStatusCode());
            }
        }
        return watchResult;
    }

    void basicAuth(HttpHeaders h, String username, String password) {
        String auth = username + ":" + password;
        byte[] encodedAuth = Base64.encodeBase64(
                auth.getBytes(Charset.forName("US-ASCII")));
        String authHeader = "Basic " + new String(encodedAuth);
        h.set("Authorization", authHeader);
    }

    void bearer(HttpHeaders h, String token) {
        String authHeader = "Bearer " + token;
        h.set("Authorization", authHeader);
    }

    private CheckResponse checkTimeout(WatchedElement cc) throws CheckException {
        RestTemplate restTemplate = new RestTemplate(getClientHttpRequestFactory(cc.getTimeout()));

        long duration = 0;
        try {
            duration = System.nanoTime();
            ResponseEntity<String> res = null;

            HttpHeaders h = new HttpHeaders();

            String url = cc.getUrl() + (cc.getParams() == null ? "" : decryptCandidate(cc.getParams()));

            LOG.info("watch " + cc.getGaugeMapKey());

            if(cc.getAuthType() == WatchedElement.AuthType.basic) {

                LOG.info("auth basic " );//+ decryptCandidate(cc.getUsername()));

                basicAuth(h, decryptCandidate(cc.getUsername()), decryptCandidate(cc.getPassword()));
                HttpEntity e = new HttpEntity(h);

                res = restTemplate.exchange(
                        url,
                        HttpMethod.GET,
                        e,
                        String.class);

            } else if (cc.getAuthType() == WatchedElement.AuthType.bearer) {
                bearer(h, decryptCandidate(cc.getBearer()));
                HttpEntity e = new HttpEntity(h);

                res = restTemplate.exchange(
                        url,
                        HttpMethod.GET,
                        e,
                        String.class);
            } else if (cc.getAuthType() == WatchedElement.AuthType.token) {
                int tokenExpire = 0;
                String token = "";

                //TODO keep token via a singleton
                // Refresh token
                while (tokenExpire <= 2) {
                    HttpHeaders hRefresh = new HttpHeaders();
                    hRefresh.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

                    MultiValueMap<String, String> map = new LinkedMultiValueMap<>();
                    map.add(CLIENT_ID_PARAM_NAME, decryptCandidate(cc.getClientId()));
                    map.add(CLIENT_SECRET_PARAM_NAME, decryptCandidate(cc.getClientSecret()));
                    map.add(GRANT_TYPE_PARAM_NAME, GRANT_TYPE_VALUE);
                    map.add(SCOPE_PARAM_NAME, SCOPE_VALUE);

                    HttpEntity<MultiValueMap<String, String>> entity = new HttpEntity<>(map, hRefresh);
                    ResponseEntity<String> resToken = restTemplate.exchange(
                            cc.getRefreshUrl(),
                            HttpMethod.POST,
                            entity,
                            String.class);

                    DocumentContext jsonContextRefresh = JsonPath.parse(resToken.getBody());
                    token = jsonContextRefresh.read("$.access_token");
                    tokenExpire = jsonContextRefresh.read("$.expires_in");
                    if(tokenExpire <= 2) {
                        sleep(5000);
                    }
                }

                bearer(h, token);
                HttpEntity e = new HttpEntity(h);

                res = restTemplate.exchange(
                        url,
                        HttpMethod.GET,
                        e,
                        String.class);

                //TODO adapt all checks to allow response tome from remote system
//                DocumentContext jsonContext = JsonPath.parse(res.getBody());
//                String status = jsonContextRefresh.read("$.status");
//                String response = jsonContextRefresh.read("$.xxx");
            } else if (cc.getAuthType() == WatchedElement.AuthType.none) {
                res = restTemplate.getForEntity(url, String.class);
            }
            duration = System.nanoTime() - duration;
            return new CheckResponse(res, duration);
        } catch (ResourceAccessException e) {
            duration = System.nanoTime() - duration;
            throw new CheckException("Read timeout after " + (duration / RESPONSE_TIME_BASE) + "ms", e);
        } catch (RestClientException e) {
            duration = System.nanoTime() - duration;
            throw new CheckException("Rest Exception after " + (duration / RESPONSE_TIME_BASE) + "ms", e);
        }
    }

    public void watchElement(WatchedElement cc) {
        LOG.info(" - Added " + cc.toString());
        mapLastWatchStatus.put(cc.getGaugeMapKey(), WatchStatus.boot);
        if(logzioEnabled) {
            EndpointGauges endpointGauges = new EndpointGauges();

            mapGauges.put(cc.getGaugeMapKey(), endpointGauges);
            Tag tagEnv = Tag.of(TAG_NAME_ENV, cc.getEnv());
            Tag tagAppName = Tag.of(TAG_NAME_APPNAME, cc.getName());
            Tag tagEndpoint = Tag.of(TAG_NAME_ENDPOINT, cc.getEndpoint());
            Tags tags = Tags.of(tagEnv, tagAppName, tagEndpoint);

            registry.gauge(GAUGE_NAME_RESPONSE_TIME, tags, endpointGauges.getAiResponseTime());
            registry.gauge(GAUGE_NAME_HTTP_STATUS, tags, endpointGauges.getAiHttpStatus());
            registry.gauge(GAUGE_NAME_LIVE_STATUS, tags, endpointGauges.getAiLiveStatus());
            registry.gauge(GAUGE_NAME_WATCH_STATUS, tags, endpointGauges.getAiWatchStatus());
        }
        taskScheduler.scheduleWithFixedDelay(new RunnableTask(ctx, cc), cc.getDelay());
    }

}
