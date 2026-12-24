# Security Policy

## Supported Versions

Use this section to tell people about which versions of your project are
currently being supported with security updates.

| Version | Supported          |
| ------- | ------------------ |
| 5.1.x   | :white_check_mark: |
| 5.0.x   | :x:                |
| 4.0.x   | :white_check_mark: |
| < 4.0   | :x:                |

## Reporting a Vulnerability

Use this section to tell people how to report a vulnerability.

Tell them where to go, how often they can expect to get an update on a
reported vulnerability, what to expect if the vulnerability is accepted or
declined, etc.

## Authentication

EzyFox Server does not check credentials by itself. Authentication is the job of a plugin that listens to the `USER_LOGIN` event. If no plugin in the zone handles `USER_LOGIN`, or the handler does not reject bad credentials, the server accepts every login request.

### What the server checks without a `USER_LOGIN` handler

When a client sends a login request, the server only does the following:

- If the username matches `user-name-pattern` (default `^[a-zA-Z0-9_.#]{3,64}$`), the user is logged in with that username. The password is never checked.
- If the username does not match and `allow-guest-login` is `true` (the default in `ezy-zone-settings.xml`), the user is logged in as a guest named `guest-name-prefix` + a number, for example `Guest#1`.
- If the username does not match and `allow-guest-login` is `false`, the login fails with `INVALID_USERNAME`.

### Consequences

- Anyone who can reach the server can log in with any username that matches the pattern, including the username of a user who is already online.
- With the default `max-session-per-user` (`15`), logging in with an online user's name adds the new session to that user. The attacker then receives the messages sent to that user and can send requests as that user.
- With `max-session-per-user` set to `1` and `allow-change-session` set to `true`, the new session replaces the user's current session, so the real user is disconnected.

### Securing login

1. Add a plugin to the zone and make it listen to `USER_LOGIN` (`<listen-events><event>USER_LOGIN</event></listen-events>` in `ezy-zone-settings.xml`).
2. In the handler, verify the credentials (password, token, ...) and throw `EzyLoginErrorException` to reject the login. The exception stops the login and the client receives the error code, for example `INVALID_PASSWORD` or `INVALID_TOKEN`.
3. Set `allow-guest-login` to `false` if your game does not need guest users.
4. Tighten `user-name-pattern` to the usernames your system actually issues.

Example handler:

```java
@EzySingleton
@EzyEventHandler(USER_LOGIN)
public class UserLoginController
    extends EzyAbstractPluginEventController<EzyUserLoginEvent> {

    private final UserService userService;

    public UserLoginController(UserService userService) {
        this.userService = userService;
    }

    @Override
    public void handle(EzyPluginContext context, EzyUserLoginEvent event) {
        String username = event.getUsername();
        String password = event.getPassword();
        if (!userService.verifyPassword(username, password)) {
            throw new EzyLoginErrorException(EzyLoginError.INVALID_PASSWORD);
        }
    }
}
```

`UserService` stands for your own account storage. Compare password hashes (for example bcrypt) instead of plain text passwords.
