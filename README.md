# DonationAlerts-Minecraft

A modification that allows you to receive events from **DonationAlerts**

Supports:
- Donation

> Since the move to the official DonationAlerts API (OAuth + Centrifugo), only donations are delivered.
> The API has no events for Twitch Bits, Twitch Points or YouTube/Twitch subscriptions,
> so the `subscribe`, `twitch/bits` and `twitch/points` sensitives are kept for compatibility but no longer activate.

Allows to:
- Send message to the chat
- Execute any Minecraft commands (include mods)

You can download this from: [Modrinth](https://modrinth.com/mod/donation-alerts-integrate), [CurseForge](https://www.curseforge.com/minecraft/mc-mods/donation-alerts-integrate) or [Releases](https://github.com/Folleach/DonationAlerts-Minecraft/releases)

## Setup

### Create your DonationAlerts application

The mod uses the official [DonationAlerts API](https://www.donationalerts.com/apidoc),
which requires an OAuth application. Every player creates their own one, it takes a minute:

1. Open [DonationAlerts → Applications](https://www.donationalerts.com/application/clients) and create a new application
2. Set the redirect URL to
   ```
   http://localhost:17846/daintegrate/callback
   ```
3. Save it, you get a **Client ID** (digits) and a **Client secret**

### Set the application in the mod

#### With minecraft command

1. Copy the **Client ID** to the clipboard and execute in your minecraft chat
   ```
   /da set
   ```
2. Copy the **Client secret** to the clipboard and execute `/da set` again

**NO NEED** to insert anything into the chat! The values are taken from your clipboard.
You can also copy both at once, separated by a space: `<client id> <client secret>`.

#### With file

1. Open (or create) the file  
   Windows: `C:\Users\<your user>\.donation-alerts-oauth`  
   Linux/macOS: `~/.donation-alerts-oauth`
2. Write
   ```properties
   client_id=12345
   client_secret=your-client-secret
   ```
3. Save

If you registered another redirect URL, add it as `redirect_uri=...` to the same file
(it must point to `localhost` or `127.0.0.1` with a free port).

The mod stores the access and refresh tokens in this file too, keep it private.
The old widget token (`~/.donation-alerts-token`) is no longer used.

### Connect to the Donation Alerts

To connect to Donation Alerts, use the command in Minecraft
```
/da connect
```
The first time, a browser page opens: log in to DonationAlerts and allow access.
After that the mod remembers the authorization and `/da connect` connects right away.
If the connection drops, the mod reconnects automatically.

To check connection status you can use command
```
/da status
```

And there is the command to disconnect
```
/da disconnect
```

## Configuration

The settings file is in `.minecraft/donation-alerts-integrate/settings.yaml`  
The file format is yaml, example:

```yaml
disableSettingsUpdateMessage: false
disableWelcomeMessage: false
triggers:
- name: default
  description: example trigger
  isActive: true
  sensitives:
  - properties:
      type: daintegrate/sensitive/donate
      value:
        from: 5
        to: 10
        currency: USD
  handlers:
  - delay: 0 # Any comment you can type here!
    properties:
      type: daintegrate/handler/message
      value:
        message: Hello, <donation_username>! This is an example message for all events from Donation Alerts
  - delay: 10
    properties:
      type: daintegrate/handler/command
      value:
        command: time set day # The sun is rising
- name: Subscribtion
  isActive: true
  sensitives:
  - properties:
      type: daintegrate/sensitive/subscribe
      value:
        type: YouTubeSubscription
  handlers:
  - properties:
      type: daintegrate/handler/message
      value:
        message: <donation_username> just subscribe to YouTube!
```

`triggers` is a list of events that can trigger by each message from donation alerts

| Property    | Description            |
| ----------- | ---------------------- |
| name        | Just a name of trigger |
| description | Description of trigger |
| isActive    | Enables or disables the trigger.<br/> If `isActive = false`, the trigger will not be activated |
| sensitive   | Conditions for trigger activation<br/>see #Sensitive for learn more |
| handlers    | Handlers inside the trigger, execute any registered commands.<br/>You can create your own mod that will add a custom handler<br/>See #Handlers for lean more |

### Sensitive

Conditions for trigger activation.  
The DonationAlertsIntegrate provides multiple sensitive

| Type                                | Description                     |
| ----------------------------------- | ------------------------------- |
| `daintegrate/sensitive/always`      | Activates for any event         |
| `daintegrate/sensitive/donate`      | Activates for specific donation |
| `daintegrate/sensitive/subscribe`   | Activates for subscribe (not delivered by the official API) |
| `daintegrate/sensitive/twitch/bits` | Activates for specific bits (not delivered by the official API) |
| `daintegrate/sensitive/twitch/points` | Activates for specific points (not delivered by the official API) |

#### Always

###### Parameters
Has no parameters

###### Example
```yaml
sensitives:
- properties:
    type: daintegrate/sensitive/always
```

#### Donate

Activates if the amount falls within the specified range (`from` <= amount <= `to`).  
And the currency matches.

###### Parameters

| Name       | Type     | Description |
| ---------- | -------- | ----------- |
| `from`     | number   | Left side number  |
| `to`       | number   | Right side number |
| `currency` | text     | Currency in the [ISO 4217](https://en.wikipedia.org/wiki/ISO_4217) code |

###### Example

```yaml
sensitives:
- properties:
    type: daintegrate/sensitive/donate
    value:
      from: 5
      to: 10
      currency: USD
```

#### Subscribe

Activates if the `type` is matches

###### Parameters

| Name       | Type     | Description |
| ---------- | -------- | ----------- |
| `type`     | enum     | Type to match, see below for available types |

###### Available types

- YouTubeSubscription
- TwitchSubscription
- TwitchFreeFollow
- TwitchGiftSubscription
- TwitchPrimeSubscription

###### Example

```yaml
sensitives:
- properties:
    type: daintegrate/sensitive/subscribe
    value:
      type: YouTubeSubscription
```

#### Twitch points

Activates if the amount of Twitch points falls within the specified range (`from` <= amount <= `to`).  

###### Parameters

| Name       | Type     | Description |
| ---------- | -------- | ----------- |
| `from`     | number   | Left side of the Twitch bits amount  |
| `to`       | number   | Right side of the Twitch bits amount |

###### Example

```yaml
sensitives:
- properties:
    type: daintegrate/sensitive/twitch/points
    value:
      from: 0
      to: 1000
```

#### Twitch bits

Activates if the amount of Twitch bits falls within the specified range (`from` <= amount <= `to`).  

###### Parameters

| Name       | Type     | Description |
| ---------- | -------- | ----------- |
| `from`     | number   | Left side of the Twitch bits amount  |
| `to`       | number   | Right side of the Twitch bits amount |

###### Example

```yaml
sensitives:
- properties:
    type: daintegrate/sensitive/twitch/bits
    value:
      from: 0
      to: 2000
```

### Handlers

Handlers for the trigger.  
Perform actions when the trigger is activated.  

| Type                          | Description                                  |
| ----------------------------- | -------------------------------------------- |
| `daintegrate/handler/message` | Adds a message to your chat                  |
| `daintegrate/handler/command` | Sends a command to the server on your behalf |

###### Delay

Each handler, in addition to the properties object, has a `delay` property, it indicates after how many ticks the command will be executed.  
By default, 1 second in minecraft is 20 ticks

###### Replace patterns

In commands and messages, you can specify patterns that will be replaced with the corresponding values.

```
<donation_message>
<donation_amount>
<donation_currency>
<donation_username>
<minecraft_playername>
```

#### Message

Adds a message to your chat

###### Parameters

| Name       | Type     | Description |
| ---------- | -------- | ----------- |
| `message`  | text     | A message which will be added to the chat |

###### Example

```yaml
handlers:
- delay: 10
  properties:
    type: daintegrate/handler/message
    value:
      message: Hello! It's day time!
```

#### Command

Sends a command to the server on your behalf

###### Parameters

| Name       | Type     | Description |
| ---------- | -------- | ----------- |
| `command`  | text     | A command which will be send to the server (**without** slash `/`) |

###### Example

```yaml
handlers:
- delay: 10
  properties:
    type: daintegrate/handler/command
    value:
      command: time set day
```

## Sub-modifications

// todo: add information abount sub modifications

## Contribute
If you want to contribute, you can:
- Translate or edit translation in the modification [here](src/main/resources/assets/daintegratew/lang) 
- See [here](https://github.com/Folleach/DonationAlerts-Minecraft/projects/1) what you can do

### TODO for adding new Minecraft version

1. Create a new module in `Modifications`, example: "fabric_1.20"
2. Add module to `Modifications/settings.gradle`
3. Create a integrate machine
   ```java
   var cfgSource = DonationAlertsIntegrateFactory.create(
        "donation-alerts-integrate",
        "settings.yaml",
        LOGGER::info);   
   ```
4. Create basic handlers
   - MessageHandler
   - CommandHandler
5. Register basic handlers
   ```java
   DonationAlertsIntegrate.configure(Constants.ModId, Constants.ModUrl)
        .registerHandler(new MessageHandler())
        .registerHandler(new CommandHandler());
   ```
6. Add information abount update settings file
   ```java
   cfgSource.addListener(settings -> { });
   ```
   **Consider the setting that allows to disable this message!**
7. Create client side commands
   - /da set
   - /da connect
   - /da status
   - /da disconnect
8. Create `DonationAlertsClient`
   ```java
   var listener = new DonationAlertsEventListener(new EventProcessor(), DonationAlertsIntegrate.getEventListeners());
   var store = new OAuthCredentialsStore(Path.of(System.getProperty("user.home"), Constants.CredentialsFileName));
   var client = new DonationAlertsClient(store, listener, statusMessage -> { }, urlToOpenInBrowser -> { });
   ```
9. Call `cfgSource.startListening()` as late as possible.  
   For start watcher on the config file
10. Create welcome message with short guide  
    Example: [fabric_1.20/ClientEntryPoint.java](Modifications/fabric_1.20/src/main/java/net/folleach/daintegrate/fabric/ClientEntryPoint.java#L183-L204)

## Required and used:
MinecraftForge: https://github.com/MinecraftForge/MinecraftForge  
DonationAlerts API: https://www.donationalerts.com/apidoc  
Gson: https://github.com/google/gson  
