# BLACK AI — Development Roadmap

Developer: **MD MOJAHIDUL ISLAM MUJAHID**  
Organization: **BLACK CYBER SECURITY BANGLADESH TEAM**

## Product goals

- Bengali-first Android personal assistant.
- Online and offline modes, with clear indication of which mode is active.
- Local model support so ordinary assistant conversations can work without an API key after the model has been downloaded.
- Optional online capabilities only when a suitable service is configured.
- Phone actions only after the user grants Android permissions and confirms sensitive actions.

## Milestones

### 0. Android foundation — started
- [x] Android application module and Compose starter screen.
- [x] App identity and developer credit.
- [x] GitHub Actions workflow for a debug APK build.
- [ ] Verify the first successful APK build and install it on a test phone.

### 1. Basic assistant experience
- [ ] Chat screen with conversation history.
- [ ] Clear online/offline status and model download status.
- [ ] Helpful error messages when a feature is unavailable.
- [ ] Bengali and English interface settings.

### 2. Voice
- [ ] Microphone permission requested only when the user taps the microphone.
- [ ] Speech-to-text with on-device recognition when the Android device supports it.
- [ ] Bengali text-to-speech, using an installed offline voice where available.
- [ ] Explain when a device requires a language pack or network connection.

### 3. Offline AI
- [ ] Select and test a compact, redistributable on-device model.
- [ ] Check device RAM, free storage, and CPU capability before download.
- [ ] Download model files only with user consent; show size and progress.
- [ ] Run inference locally without sending chat content to a server.
- [ ] Provide a clear fallback if the phone cannot run the selected model.

### 4. Online AI
- [ ] Add an optional online provider only after selecting a provider and reviewing its cost and privacy terms.
- [ ] Keep provider secrets on a secure backend; never embed private API keys in the APK or public repository.
- [ ] Do not make paid APIs mandatory for core offline use.

### 5. Permission-based phone actions
- [ ] App launching and local utility actions.
- [ ] Alarms and timers using Android-supported APIs.
- [ ] Calls and SMS only after runtime permission and clear user confirmation, following Android role and platform restrictions.
- [ ] Never silently send messages, place calls, or control another person's device.

## Security and privacy rules

- Ask for permissions at the point a feature is used, and explain why.
- Do not collect contacts, SMS, call history, microphone audio, or location unless a feature genuinely needs it and the user explicitly enables it.
- Keep secrets out of source control. Use backend secrets for server-side integrations.
- Do not claim a feature is offline unless it has been tested without network access.
- Do not claim a build is successful until GitHub Actions reports success and the APK artifact is available.

## Current implementation status

The repository currently contains a starter Android application interface and a GitHub Actions workflow. AI inference, voice recognition, TTS, and phone-control features are not implemented yet.
