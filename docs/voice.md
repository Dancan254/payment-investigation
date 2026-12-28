[← Back to the README](../README.md)

# The voice demo

The Compose stack connects the complete phone-call flow:

```text
Zoiper → Asterisk FastAGI → DeepSeek ASR
       → Spring AI conversation service → DeepSeek chat + existing business services
       → DeepSeek TTS → Asterisk playback → Caller
```

One `DEEPSEEK_API_KEY` is used for chat, speech recognition, and speech synthesis. DeepSeek ASR and TTS calls are billed separately; automated tests replace them with deterministic doubles.

### Connect Zoiper

1. Start the stack with `DEEPSEEK_API_KEY` set as shown in [Running it](running.md).
2. Create a SIP account in Zoiper using these local-demo values:

   | Setting | Value |
   | --- | --- |
   | Username | `1000` |
   | Password | `atlas-demo-password` |
   | Domain / server | `localhost` |
   | Transport | UDP |
   | Port | `5060` |

   Use the computer's LAN address instead of `localhost` if Zoiper runs on another device. The simplest demo runs Zoiper on the same computer as Docker.

3. Dial extension **`7000`**.
4. When prompted, provide account `ACC-1001` and reference `PAY-APPLIED-NO-TOKEN`.
5. Listen to the verified result and say **yes** to create the case, or **no** to decline.

The call is bound to `VOICE_TENANT_ID`, which defaults to `TENANT_A`. Spoken details never authenticate the caller. Set `VOICE_TENANT_ID=TENANT_B` before startup to use tenant B and account `ACC-2001` instead. `DEEPSEEK_TTS_VOICE` accepts `stella` or `tide`.

Asterisk records at most 12 seconds per turn and stops after two seconds of silence. The adapter plays each verified reply before listening again and ends the call after case creation. DeepSeek's raw 24 kHz PCM output is stored as Asterisk-native `.sln24` audio, so no FFmpeg or separate audio-conversion tool is needed. `asterisk/extensions.conf` records the complete call through MixMonitor. To copy the demo recordings to the host:

```bash
mkdir -p recordings
docker compose cp asterisk:/var/lib/asterisk/recordings/. ./recordings
```

The synchronous FastAGI design deliberately avoids streaming audio, WebSockets, and a second orchestration service. It is a small local demonstration, not a production telephony deployment.
