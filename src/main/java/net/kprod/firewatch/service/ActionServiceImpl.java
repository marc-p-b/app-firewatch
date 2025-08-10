package net.kprod.firewatch.service;

import net.kprod.firewatch.data.WatchedElement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

@Service
public class ActionServiceImpl implements ActionService {
    public static final String SLACK_FACE_ZAP = ":zap:";
    public static final String SLACK_FACE_OK = ":+1:";
    public static final String SLACK_FACE_KO = ":skull:";

    @Autowired
    private SlackService slackService;

    private Logger LOG = LoggerFactory.getLogger(ActionService.class);

    @Override
    public void requestActionWhenDown(WatchedElement we) {

        for(String channelName : we.getSlackChannels()) {
            slackService.sendChannelMessage(channelName, SLACK_FACE_ZAP + " request `" + we.getName() + "` to restart");
        }

        RestTemplate restTemplate = new RestTemplate();
        try {
            ResponseEntity<String> responseEntity = restTemplate.getForEntity(we.getDownActionUrl(), String.class);
            if (responseEntity.getStatusCode().is2xxSuccessful()) {
                for (String channelName : we.getSlackChannels()) {
                    slackService.sendChannelMessage(channelName, SLACK_FACE_OK + " request `" + we.getName() + "` successfull");
                    LOG.info("Response {}", responseEntity);
                }
            } else {
                for (String channelName : we.getSlackChannels()) {
                    slackService.sendChannelMessage(channelName, SLACK_FACE_KO + " request `" + we.getName() + "` failed");
                    LOG.info("Response {}", responseEntity);
                }
            }
        } catch (Exception e) {
            LOG.error("Failed to call {} exception {}", we.getDownActionUrl(), e.getMessage());
        }
    }
}
