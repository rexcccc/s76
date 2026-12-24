# JurassicPay (Fabric 1.21.11)

A Jurassic Park themed DonutSMP payment tracker and HUD utility inspired by `donutpay`.
100% client-side, no external network calls, no webhooks, and no automatic `/pay` macros.

## Features
- **Amber Chat Formatting:** Colors incoming payments (Jungle Green), outgoing payments (InGen Red), and high-value alerts (Amber Gold).
- **Apex Payout Popups:** Animated Jurassic Park banner popups with glowing bars and ember particles when you receive or send payments above your threshold (default: `$5B`).
- **Park Profit HUD:** Tracks daily net profit, total received, total sent, sell income, and buy spend. Persists across restarts in `config/jurassicpay-state.json`.
- **Hunt Streak HUD:** Tracks current win streak and best streak with hotkeys.
- **Fence Tax HUD:** Tracks estimated tax / house cut based on your configured percentage.
- **High-Voltage `/pay` Confirm:** Prompts you before sending any `/pay` above your threshold so you don't mistype zeros.
- **Draggable HUD Editor:** Press the Edit HUD keybind to drag cards anywhere on screen.
- **In-Game Settings:** Toggle modules, adjust thresholds, tax %, sound alerts, and colors right in Minecraft.

## Default Keybinds
| Action | Key |
| --- | --- |
| Open Park Settings | `J` |
| Start / Pause Park Profit | `P` |
| Reset Park Profit | `R` |
| Hunt Streak +1 | `Up Arrow` |
| Reset Hunt Streak | `Down Arrow` |
| Edit HUD Layout | `H` |

*(All keybinds can be changed under Options -> Controls -> Key Binds -> JurassicPay.)*

## How to Build the `.jar`
1. Install **Java 21** (JDK 21) and **Gradle 9.3** (or open this folder in **IntelliJ IDEA**, which handles Gradle automatically).
2. Check `fabric_version` in `gradle.properties` if Fabric releases a newer API build for `1.21.11`.
3. Run:
   ```bash
   gradle build
   ```
4. Grab the compiled JAR from `build/libs/jurassicpay-1.0.0.jar` (not the `-sources.jar`).
5. Drop it into `.minecraft/mods/` alongside **Fabric API** for `1.21.11`.

## Disclaimer
Use responsibly. DonutSMP does not maintain an official mod whitelist and prohibits automated economy macros and gambling mods. This mod is strictly a visual tracker and manual confirmation prompt.
