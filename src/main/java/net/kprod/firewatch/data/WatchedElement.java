package net.kprod.firewatch.data;

import net.kprod.firewatch.exc.ConfigException;

import java.util.List;
import java.util.stream.Collectors;

public class WatchedElement {
    private String env;
    private String name;
    private String endpoint;
    private String url;
    private String params;
    private int timeout;
    private int retry;
    private int delay;
    private int retry_delay;
    private String content;
    private List<String> listGroups;
    private List<String> slackChannels;
    private boolean active;
    private String username;
    private String password;
    private String bearer;
    private AuthType authType = AuthType.none;
    private String clientId;
    private String clientSecret;
    private String refreshUrl;
    private String refreshParams;
    private String downActionUrl;

    public enum AuthType {
        basic,
        bearer,
        token,
        none;
    }

    public static class Builder {
        private String env;
        private String name;
        private String endpoint;
        private String url;
        private String params;
        private int timeout;
        private int retry;
        private int delay;
        private int retry_delay;
        private String content;
        private List<String> listGroups;
        private List<String> slackChannels;
        private boolean active;
        private String username;
        private String password;
        private String bearer;
        private AuthType authType = AuthType.none;
        private String clientId;
        private String clientSecret;
        private String refreshUrl;
        private String refreshParams;
        private String downActionUrl;


        public WatchedElement build() throws ConfigException {
            WatchedElement cc = new WatchedElement();

            if(authType == AuthType.bearer && bearer == null) {
                throw new ConfigException("Error : bearer required for element : " + name);
            }

            if(authType == AuthType.basic && (username == null || password == null)) {
                throw new ConfigException("Error : username/password required for element : " + name);
            }
            cc.env = env;
            cc.name = name;
            cc.endpoint = endpoint;
            cc.url = url;
            cc.params = params;
            cc.timeout = timeout;
            cc.retry = retry;
            cc.delay = delay;
            cc.retry_delay = retry_delay;
            cc.content = content;
            cc.listGroups = listGroups;
            cc.slackChannels = slackChannels;
            cc.active = active;
            cc.username = username;
            cc.password = password;
            cc.bearer = bearer;
            cc.authType = authType;
            cc.clientId = clientId;
            cc.clientSecret = clientSecret;
            cc.refreshUrl = refreshUrl;
            cc.refreshParams = refreshParams;
            cc.downActionUrl = downActionUrl;

            return cc;
        }

        public Builder setEnv(String env) {
            this.env = env;
            return this;
        }

        public Builder setName(String name) {
            this.name = name;
            return this;
        }

        public Builder setUrl(String url) {
            this.url = url;
            return this;
        }

        public Builder setParams(String params) {
            this.params = params;
            return this;
        }

        public Builder setTimeout(int timeout) {
            this.timeout = timeout;
            return this;
        }

        public Builder setRetry(int retry) {
            this.retry = retry;
            return this;
        }

        public Builder setDelay(int delay) {
            this.delay = delay;
            return this;
        }

        public Builder setRetry_delay(int retry_delay) {
            this.retry_delay = retry_delay;
            return this;
        }

        public Builder setContent(String content) {
            this.content = content;
            return this;
        }

        public Builder setListGroups(List<String> listGroups) {
            this.listGroups = listGroups;
            return this;
        }

        public Builder setSlackChannels(List<String> slackChannels) {
            this.slackChannels = slackChannels;
            return this;
        }

        public Builder setActive(boolean active) {
            this.active = active;
            return this;
        }

        public Builder setUsername(String username) {
            this.username = username;
            return this;
        }

        public Builder setPassword(String password) {
            this.password = password;
            return this;
        }

        public Builder setBearer(String bearer) {
            this.bearer = bearer;
            return this;
        }

        public Builder setAuthType(AuthType authType) {
            this.authType = authType;
            return this;
        }

        public Builder setEndpoint(String endpoint) {
            this.endpoint = endpoint;
            return this;
        }

        public Builder setClientId(String clientId) {
            this.clientId = clientId;
            return this;
        }

        public Builder setClientSecret(String clientSecret) {
            this.clientSecret = clientSecret;
            return this;
        }

        public Builder setRefreshUrl(String refreshUrl) {
            this.refreshUrl = refreshUrl;
            return this;
        }

        public Builder setRefreshParams(String refreshParams) {
            this.refreshParams = refreshParams;
            return this;
        }

        public Builder setDownActionUrl(String downActionUrl) {
            this.downActionUrl = downActionUrl;
            return this;
        }
    }

    public String getEnv() {
        return env;
    }

    public String getName() {
        return name;
    }

    public String getUrl() {
        return url;
    }

    public String getParams() {
        return params;
    }

    public int getTimeout() {
        return timeout;
    }

    public int getRetry() {
        return retry;
    }

    public int getDelay() {
        return delay;
    }

    public int getRetry_delay() {
        return retry_delay;
    }

    public String getContent() {
        return content;
    }

    public List<String> getListGroups() {
        return listGroups;
    }

    public List<String> getSlackChannels() {
        return slackChannels;
    }

    public boolean isActive() {
        return active;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    public String getBearer() {
        return bearer;
    }

    public AuthType getAuthType() {
        return authType;
    }

    public String getEndpoint() {
        return endpoint;
    }

    public String getClientId() {
        return clientId;
    }

    public String getClientSecret() {
        return clientSecret;
    }

    public String getRefreshUrl() {
        return refreshUrl;
    }

    public String getRefreshParams() {
        return refreshParams;
    }

    public String getDownActionUrl() {
        return downActionUrl;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();

        sb.append(env).append(".").append(name).append(".").append(endpoint).append(" :");
        sb.append(" url [").append(url).append("]");
        sb.append(" t, r, d, r, d [")
                .append(timeout).append(", ")
                .append(retry).append(", ")
                .append(delay).append(", ")
                .append(retry_delay).append("]");

        if (content != null) {
            sb.append(" content [").append(content).append("]");
        }

        if (downActionUrl != null) {
            sb.append(" restart [enabled]");
        }

        sb.append(" auth [").append(authType).append("]");

        if(listGroups != null) {
            sb.append(" recipients [").append(listGroups.stream().collect(Collectors.joining(", "))).append("]");
        }
        sb.append(" channel [").append(slackChannels).append("]");
        if (active == false) {
            sb.append(" [disabled]");
        }
        return sb.toString();
    }

    public String toSlack() {
        StringBuilder sb = new StringBuilder();
        sb.append("`").append(env).append(".").append(name).append(".").append(endpoint).append("` :");
        sb.append(" url `").append(url).append("`");

        sb.append(" channels ")
                .append(slackChannels.stream()
                        .map(g -> "`" + g + "`")
                        .collect(Collectors.joining(", ")));

        if (active == false) {
            sb.append(" `disabled`");
        }
        return sb.toString();
    }

    public String toSlackDetails() {
        StringBuilder sb = new StringBuilder();

        sb.append("`").append(env).append(".").append(name).append(".").append(endpoint).append("` :");
        sb.append(" url `").append(url).append("`");
        if(params != null) {
            sb.append(" `+params`");
        }
        sb.append(" t/r/d/rd ")
                .append("`").append(timeout).append("`/")
                .append("`").append(retry).append("`/")
                .append("`").append(delay).append("`/")
                .append("`").append(retry_delay).append("`");

        if (content != null) {
            sb.append(" content `").append(content).append("`");
        }

        sb.append(" auth `").append(authType).append("`");

        if(listGroups != null) {
            sb.append(" recipients ")
                    .append(listGroups.stream()
                            .map(g -> "`" + g + "`")
                            .collect(Collectors.joining(", ")));

        }
        sb.append(" channels ")
                .append(slackChannels.stream()
                        .map(g -> "`" + g + "`")
                        .collect(Collectors.joining(", ")));

        if (active == false) {
            sb.append(" `disabled`");
        }
        return sb.toString();
    }

    public String getGaugeMapKey() {
        return getEnv() + "." + getName() + "." + getEndpoint();
    }
}
