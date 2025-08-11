package net.kprod.firewatch.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ulisesbocchio.jasyptspringboot.configuration.EnvCopy;
import net.kprod.firewatch.data.WatchedElement;
import net.kprod.firewatch.data.config.Element;
import net.kprod.firewatch.data.config.FWConfigJson;
import net.kprod.firewatch.data.config.Recipient;
import net.kprod.firewatch.exc.ConfigException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class Configure {
    private Logger LOG = LoggerFactory.getLogger(this.getClass());

    @Autowired
    private WatchService watchService;

    @Autowired
    private MailService mailService;

    @Autowired
    private SlackService slackService;

    @Value("${firewatch.slack.welcome.enabled}")
    private boolean enabledWelcome;

    @Value("${firewatch.slack.welcome.list}")
    private boolean enabledWelcomeList;

    @Value("${firewatch.slack.channel.allow.fallback}")
    private boolean allowFallback;

    @Value("${firewatch.slack.channel.app-default}")
    private String defaultChannel;

    @Value("${firewatch.slack.channel.test-on-startup}")
    private boolean SlackStartupTestEnable;

    private List<WatchedElement> listCC = new ArrayList<>();

    @Value("${firewatch.config.filename:config.json}")
    private String configFilename;

    //TODO startup with optional mail service

    @PostConstruct
    public void configureAtStartup() {
        LOG.info("- Startup configuration loading");
        watchService.configure();
        slackService.configure();
        slackService.defaultChannelMessage("Starting...");

        FWConfigJson configJson;
        try {
            URL rsConfig = Configure.class.getClassLoader().getResource(configFilename);
            Path pathConfig = Paths.get(rsConfig.toURI());

            ObjectMapper objectMapper = new ObjectMapper();
            configJson = objectMapper.readValue(pathConfig.toFile(), FWConfigJson.class);

            for (Recipient r : configJson.getRecipients()) {
                mailService.setRecipient(r.getName(), r);
            }

            for (Element e : configJson.getElements()) {

                List<String> slackChannels = e.getSlackChannels();
                if(slackChannels == null || slackChannels.isEmpty() && allowFallback) {
                    slackChannels = configJson.getDefaults().getSlackChannels();
                    if(slackChannels == null || slackChannels.isEmpty()) {
                        slackChannels = Arrays.asList(defaultChannel);
                    }
                }

                WatchedElement cc = new WatchedElement.Builder()
                        .setEnv(e.getEnv())
                        .setName(e.getName())
                        .setEndpoint(e.getEndpoint())
                        .setUrl(e.getUrl())
                        .setParams(e.getParams())
                        .setContent(e.getContent())
                        .setAuthType(e.getAuthType()!= null ? WatchedElement.AuthType.valueOf(e.getAuthType()) : WatchedElement.AuthType.none)
                        .setUsername(e.getUsername())
                        .setPassword(e.getPassword())
                        .setBearer(e.getBearer())
                        .setListGroups(e.getRecipients())
                        .setDelay(e.getDelay() != null ? e.getDelay() : configJson.getDefaults().getDelay())
                        .setRetry(e.getRetry() != null ? e.getRetry() : configJson.getDefaults().getRetry())
                        .setRetry_delay(e.getRetryDelay() != null ? e.getRetryDelay() : configJson.getDefaults().getRetryDelay())
                        .setTimeout(e.getTimeout() != null ? e.getTimeout() : configJson.getDefaults().getTimeout())
                        .setSlackChannels(slackChannels)
                        .setActive(e.getEnabled() != null ? e.getEnabled() : true)
                        .setClientId(e.getClientId())
                        .setClientSecret(e.getClientSecret())
                        .setRefreshUrl(e.getRefreshUrl())
                        .setRefreshParams(e.getRefreshParams())
                        .setDownActionUrl(e.getDownActionUrl())
                        .build();

                listCC.add(cc);
                //watchService.checkUrl(cc, true);

            }
        } catch (IOException e) {
            LOG.error("Failed to load config", e);
            throw new RuntimeException(e);
        } catch (ConfigException e) {
            LOG.error("Failed to configure an element", e);
            throw new RuntimeException(e);
        } catch (URISyntaxException e) {
            LOG.error("Failed to load config", e);
            throw new RuntimeException(e);
        }

        for(WatchedElement cc : listCC) {
            watchService.watchElement(cc);
        }

        // SLACK TESTS
        if(SlackStartupTestEnable) {
            LOG.info("Test app channel");
            slackService.defaultChannelMessage("Test app channel");

            for(String channel : configJson.getDefaults().getSlackChannels()) {
                LOG.info("Test default channels");
                slackService.sendChannelMessage(channel, SlackServiceImpl.SLACK_FACE_ROBOT + " Test default channel");
            }

            for(WatchedElement e : listCC) {
                for(String channel : e.getSlackChannels()) {
                    String testMessage = "Test " + e.getGaugeMapKey() + " channels";
                    LOG.info(testMessage);
                    slackService.sendChannelMessage(channel, SlackServiceImpl.SLACK_FACE_ROBOT + testMessage);
                }
            }
        }

        slackSummary();
    }

    private void slackSummary() {
        if(enabledWelcome == false) {
            return;
        }

        StringBuilder sbSummary = new StringBuilder()
                .append("I'm monitoring `").append(getListCC().size()).append("` urls (")
                .append(
                        getListCC().stream()
                                .sorted(Comparator.comparing(WatchedElement::getName))
                                .map(cc -> "`" + cc.getGaugeMapKey() + "`")
                                .collect(Collectors.joining(", ")))
                .append("). Have a good day :sun_with_face:");
        slackService.defaultChannelMessage(sbSummary.toString());

        if(enabledWelcomeList == false) {
            return;
        }
        for (WatchedElement cc : listCC) {
            slackService.defaultChannelMessage(" >" + cc.toSlack());
        }
    }

    public List<WatchedElement> getListCC() {
        return listCC;
    }
}