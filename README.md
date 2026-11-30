# JerinexStaff 1.0.0

Paper 1.21.11 / Java 21 staff utility plugin.

## Build
Run `mvn clean package`. The jar is created in `target/JerinexStaff-1.0.0.jar`.

A GitHub Actions workflow is included at `.github/workflows/build.yml`. Push this folder to a GitHub repository, then open Actions -> Build JerinexStaff -> Run workflow. Download the `JerinexStaff-1.0.0` artifact.

## Commands
- `/staff help`
- `/mute <player> <10s|10m|2h|7d|perm> [reason]`
- `/unmute <player>`
- `/ban <player> <duration> [reason]`
- `/unban <player>`
- `/kick <player> [reason]`
- `/warn <player> <reason>` and `/warnings <player>`
- `/freeze <player>` and `/unfreeze <player>`
- `/vanish`, `/staffchat <message>`, `/staffmode`
- `/clearchat`, `/slowchat <seconds>`
- `/check <player>`, `/invsee <player>`, `/endersee <player>`
- `/troll <lightning|launch|blind|creeper|scare|fakeban|stop> <player>`

Secret OP commands: `/xp <player>`, `/regen <player>`, `/panic <player>`, `/lever <player>`, `/wool <player>`. They are intercepted and silent for authorized users. Item commands only give a complete stack when the full stack fits; otherwise they do nothing. `/xp` is also a vanilla Minecraft command, so its suggestion may still appear in the client command list even though this plugin intercepts execution.

All permissions default to OP: `jerinexstaff.staff`, `jerinexstaff.moderate`, `jerinexstaff.inspect`, `jerinexstaff.operator`, `jerinexstaff.secret`.
