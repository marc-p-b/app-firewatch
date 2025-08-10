package net.kprod.firewatch.service;

import com.mailjet.client.ClientOptions;
import com.mailjet.client.MailjetClient;
import com.mailjet.client.errors.MailjetException;
import com.mailjet.client.transactional.SendContact;
import com.mailjet.client.transactional.SendEmailsRequest;
import com.mailjet.client.transactional.TransactionalEmail;
import com.mailjet.client.transactional.response.SendEmailsResponse;
import net.kprod.firewatch.data.config.Recipient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class MailServiceImpl implements MailService {
    private Logger LOG = LoggerFactory.getLogger(WatchService.class);

    @Value("${firewatch.email.enable}")
    private boolean enable;

    @Value("${firewatch.email.startup.email}")
    private String startupTestEmail;

    @Value("${firewatch.email.mailjet.apikey.public}")
    private String mailjetApiKeyPublic;

    @Value("${firewatch.email.mailjet.apikey.private}")
    private String mailjetApiKeyPrivate;

    private Map<String, Recipient> mapGroups;

    private MailjetClient mailjetClient;

    @PostConstruct
    public void initMailjetClient() {
        ClientOptions options = ClientOptions.builder()
                .apiKey(mailjetApiKeyPublic)
                .apiSecretKey(mailjetApiKeyPrivate)
                .build();

        mailjetClient = new MailjetClient(options);

        if(startupTestEmail.length() > 0) {
            String []to = {startupTestEmail};
            sendMailjetMessage(to, "Firewatch has started", "Just to notice you that Firewatch has started");
        }
    }

    public void setRecipient(String name, Recipient r) {
        if(mapGroups == null) {
            mapGroups = new HashMap<>();
        }
        LOG.info(" - Create recipient [{}] with [{}] address", name, r.getEmails().size());
        mapGroups.put(name, r);
    }

    @Override
    public void sendGroupMessage(List<String> groups, String subject, String body) {
        if(enable == false) {
            LOG.info("- Email messaging is disabled (group message requested)");
            LOG.info("- ------- MESSAGE ----- -");
            LOG.info(body);
            LOG.info("- --------------------- -");
            return;
        }

        //TODO bug here if no adresses !
        List<String> addresses = groups.stream()
                .flatMap(g -> mapGroups.get(g).getEmails().stream())
                .collect(Collectors.toList());

        String[]to = addresses.stream().toArray(String[]::new);
        sendSimpleMessage(to, subject, body);
    }

    public void sendSimpleMessage(String[] to, String subject, String body) {
        if(enable) {
            sendMailjetMessage(to, subject, body);
        } else {
            LOG.info("- Email messaging is disabled");
            LOG.info("- to [{}]", to);
            LOG.info("- subject [{}]", subject);
            LOG.info("- ------- MESSAGE ----- -");
            LOG.info(body);
            LOG.info("- --------------------- -");
        }

    }

    private void sendMailjetMessage(String[] to, String subject, String body) {
        if (mailjetClient == null) {
            initMailjetClient();
        }


        List<SendContact> listTo = new ArrayList<>();
        for(String toItem : to) {
            listTo.add(new SendContact(toItem));
        }

        TransactionalEmail message = TransactionalEmail
                .builder()
                .from(new SendContact("noreply@lamaisonsaintgobain.fr", "firewatch"))
                .to(listTo)
                .htmlPart(body)
                .subject(subject)
                .build();

        SendEmailsRequest request = SendEmailsRequest
                .builder()
                .message(message)
                .build();
        try {
            SendEmailsResponse response = request.sendWith(mailjetClient);

            System.out.println(response);
        } catch (MailjetException e) {
            LOG.error("Failed to send email", e);
        }
    }

}
