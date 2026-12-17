# Eaglercraft Online Realms: porting kit

Everything a new version needs to get the same Realms as 1.14.4 U15: hosting (Private/Public), Secure Mode
(/register, /login), Players & Bans, the Realms tab, Join with Code, two-noun codes on eaglerhost.xyz.

## What is shared (copy as is, no changes)

| Piece | File | Notes |
|---|---|---|
| Realms server | `realms-hub/hub.mjs` (deploy zip) | Already accepts any version: it reads the host's protocol number and runs other versions through ViaProxy. Nothing to change per version. |
| Realms list API | account worker `/api/realms` | Version-independent. |
| Browser side | `eaglercraftonline/eaglercraft-online-net.js` (the "Realms" block) | Host tunnel (direct `wss://hub.eaglerhost.xyz/realm`, Wisp fallback), poll/send, public list, join address. Same functions for every version. |
| Wisp hook | `window.__wispcraftTcp` in `wispcraft.js` | Needed for the fallback route. |

## What each version needs (Java, about 8 hook points)

Copy these from `src/main/java/eaglercraftonline/` and fix imports/mappings for the version:

| File | What changes per version |
|---|---|
| `RealmHost.java` | `PROTOCOL` and `VERSION` (e.g. 1.8.8 = 47, 1.12.2 = 340, 1.19.2 = 760, 1.21.1 = 767). The packet-id of Login Start in the login state (0 in every version so far). The Eaglercraft skin bytes added to Login Start (check that version's `CLoginStartPacket.readPacketData`). |
| `RealmGuard.java` | Server classes by that version's names: `ServerPlayerEntity`/`EntityPlayerMP`, `WorldSavedData`/`SavedData`, chat component class, title packet. Logic stays identical. |
| `RealmsScreen.java`, `RealmHostScreen.java`, `RealmPlayersScreen.java` | GUI base classes (`Screen` vs `GuiScreen`), button constructor, list widget. Layout and text stay identical. |

Hook points in the version's own code (search for `eaglercraftonline.Realm` in 1.14 to see each one):

1. **Integrated server channel data** (`SingleplayerServerController.runTick`): realm channels (`realm-*`) go to `RealmHost.fromServer` instead of the LAN relay; channel close goes to `RealmHost.channelClosed`.
2. **LAN config IPC** (`EaglerIntegratedServerWorker`, `IPCPacket17ConfigureLAN`): cap view distance to 6 while open; `RealmGuard.setOpen(open, secure)`.
3. **Pause**: the world never pauses while `RealmHost.isHosting()` (Minecraft's pause flag).
4. **Every frame**: `RealmHost.frame()` in the game loop (lower ping); `RealmHost.tick()` in the client tick.
5. **Owner check** (`EaglerMinecraftServer`, `isServerOwner`/`func_213199_b`): only the local channel is the owner.
6. **Login**: refuse the host's name and banned names from outside (`NetHandlerLoginServer.tryAcceptPlayer`).
7. **Play handler**: chat -> `RealmGuard.onChat`; movement -> `RealmGuard.holdStill`; dig/use/click/inventory/vehicle/entity -> `RealmGuard.blocked`; tick -> `RealmGuard.tick`; disconnect -> `RealmGuard.left`; join (PlayerList) -> `RealmGuard.joined`.
8. **Menus**: main menu Credits -> Realms; pause menu Open to LAN -> Realms; Singleplayer "Join Shared World" -> Join a Realm; client chat handler hides the `[eo-realm-bans]` reply (`RealmHost.onChat`).

## Test checklist (same as 1.14.4)

- [ ] Open a Public realm: code shows within seconds, it appears in another client's Realms tab.
- [ ] Join from the same version, from 1.14.4, and from Java 1.21.x (ViaProxy).
- [ ] Secure Mode: /register, leave, /login; wrong password 3x kicks; host's name refused.
- [ ] Players & Bans: kick, ban (can't rejoin), unban, reset login.
- [ ] Guest leaving doesn't close the world; guests aren't operators.
- [ ] Close Realm puts the view distance back.
