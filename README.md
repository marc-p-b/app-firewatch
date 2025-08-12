# Firewatch

## Purpose

Firewatch is a light and simple web monitoring service.

Firewatch is able to watch several urls, check content and track performances.

Alerts can be sent through slack or mail (using mailjet).

Metrics can be provided to logz.io.

Feel free to contribute or fork.

## Configuring

### Slack (optional)

Edit `application.yml` and set your app token using the key `firewatch.slack.token`

### Mailjet (optional)

Edit `application.yml` and set `firewatch.email.mailjet.apikey.public` and `firewatch.email.mailjet.apikey.private`

### Logz.io (optional)

Edit `application.yml` and set your token using the key : `firewatch.logzio.metrics.token`

### config.json

This json file defines endpoints to watch, defaults, and mail recipients for alerts.

#### Defaults block

Defines default values for all endpoints.

Each endpoint is tested every `delay` ms.
When tested, endpoint may respond within `timeout` ms.
If `timeout` is reached, it may test another `retry` times, with a delay of `retry_delay` ms. 

Default channel is set to `slack_channel` value. 

```
  "defaults" : {
    "delay" : 120000,                   # default delay between two tests
    "timeout": 1000,                    # default request timeout (ms)
    "retry": 3,                         # default max retries
    "retry_delay" : 1000,               # default delay between two retries
    "slack_channel" : "firewatch"       # default channel
  }
```

#### Recipients block

Defines a list of named mail recipients.

```
  "recipients" :
    [{
        # first recipient is a single email address
        "name":"email1",
        "emails":["email1@domain.net"]
    },{
        # second recipient is a group of email address
        "name":"group1",
        "emails":["email1@domain.net","email2@domain.net"]
  }]
```

#### Endpoints

Defines a list of named endpoints

```
  "elements" : [{
    "name": "my website",                           # endpoint name
    "url": "https://www.mysite.net/",               # base url
    "enabled": false,                               # enabled (optional, default true)
    "delay" : 120000,                               # specific delay (optional, unless use default)
    "timeout": 1000,                                # specific timeout (optional, unless use default)
    "retry": 3,                                     # specific max retries (optional, unless use default)
    "retry_delay" : 1000,                           # specific retry delay (optional, unless use default)
    "params": "/up",                                # add params to url (path, credentials..) (optionnal)
    "content": "find this content",                 # find a content in response body (optionnal)
    "auth_type" : "basic",                          # define authentication (none, basic, bearer, default none)
    "username": "user",                             # define auth basic user (optionnal)
    "password": "pwd",                              # define auth basic password (optionnal)
    "bearer": "when auth_type bearer is used",      # define auth bearer (optionnal)
    "slack_channel" : "channel"                     # specific channel (optionnal)
  }]
```

### Secret encoding

Secrets can be encoded, to avoid a plain text exposure of them.

We use `Jasypt` and by default `PBEWithMD5AndDES` algorithm.

Encoding key is set through `jasypt.encryptor.password` property, which is by default initiated by `FIREWATCHKEY` env var.

Every value in `application*.yml` or `config.json` can be encoded, using `ENC()` :

```
{
    "name": "stackoverflow",
    "url": "https://stackoverflow.com",
    "params": "ENC(Xm75ipSHYyr1F5xP8RuS6g==)",      # encoded version of "/tags"
    "recipients": ["group_a","group_b"]
  }
```

To encode values, use jasypt scripts (http://www.jasypt.org/download.html) :

```
./encrypt.sh input="my-secret-value" password="my-jasypt-key"

----ENVIRONMENT-----------------
Runtime: Oracle Corporation OpenJDK 64-Bit Server VM 14.0.1+7 

----ARGUMENTS-------------------
input: my-secret-value
password: my-jasypt-key

----OUTPUT----------------------
KAZiUtn2BKuVPSydvVpJzqz+5h8ukrni        <<< THIS IS YOUR ENCODED VALUE
```

Remember to set your proper `FIREWATCHKEY` (see below)

You may encode all usernames and password, bearers,...

### Environment vars

`CONFIG_JSON_PATH` must point to the config.json file
`FIREWATCHKEY` must contain encoding key

### Firewatch basic auth

Firewatch API sets by default a basic auth for all API urls.

`firewatch.auth.user.admin.username` : admin username (`admin`, by default)
`firewatch.auth.user.admin.password` : admin password (`password`, by default)

To create a new auth basic password, use `/pwd` firewatch API.

### Local startup

Start the app locally running those commands :

(from project root directory)

```
export CONFIG_JSON_PATH=config/config.jsonexport CONFIG_JSON_PATH=config/config.json
java -jar target/app.jar
```
