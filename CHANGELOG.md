# [3.271.0](https://github.com/tolgee/tolgee-platform/compare/v3.270.15...v3.271.0) (2027-01-02)


### Features

* merge branches with MCP tools ([#4243](https://github.com/tolgee/tolgee-platform/issues/4243)) ([160a616](https://github.com/tolgee/tolgee-platform/commit/160a616c4709ed9503e1c83bba17db453cb43cea))

## [3.270.15](https://github.com/tolgee/tolgee-platform/compare/v3.270.14...v3.270.15) (2027-01-02)


### Bug Fixes

* answer 400 instead of 500 for a comment that is empty after removing mentions ([#4292](https://github.com/tolgee/tolgee-platform/issues/4292)) ([ff94e56](https://github.com/tolgee/tolgee-platform/commit/ff94e56d93517fa6c5a9ae33035bad6011325e16))
* generate the TOTP secret on the server ([#4293](https://github.com/tolgee/tolgee-platform/issues/4293)) ([0baaec3](https://github.com/tolgee/tolgee-platform/commit/0baaec3709784a83a577f2a2508fe79ace042d54))

## [3.270.14](https://github.com/tolgee/tolgee-platform/compare/v3.270.13...v3.270.14) (2027-01-02)


### Bug Fixes

* tighten permission checks when changing project member permissions ([#4295](https://github.com/tolgee/tolgee-platform/issues/4295)) ([d1a5fa3](https://github.com/tolgee/tolgee-platform/commit/d1a5fa3147f40626f3d2cfcbdd2268757d5966d8))

## [3.270.13](https://github.com/tolgee/tolgee-platform/compare/v3.270.12...v3.270.13) (2027-01-02)


### Bug Fixes

* respect reviewed translation protection in batch jobs and auto-translation ([#4285](https://github.com/tolgee/tolgee-platform/issues/4285)) ([d750224](https://github.com/tolgee/tolgee-platform/commit/d750224f504c1f1ce80ebc248ceb5aa10c5e57a5))

## [3.270.12](https://github.com/tolgee/tolgee-platform/compare/v3.270.11...v3.270.12) (2027-01-01)


### Bug Fixes

* keep profile edits made while the browser time zone is being saved ([#4288](https://github.com/tolgee/tolgee-platform/issues/4288)) ([45281a1](https://github.com/tolgee/tolgee-platform/commit/45281a1a97d332bd5b9f1fdcdde99bf738b5b949))

## [3.270.11](https://github.com/tolgee/tolgee-platform/compare/v3.270.10...v3.270.11) (2027-01-01)


### Bug Fixes

* keep the retry limit of failing batch chunks when the queue is repopulated ([#4274](https://github.com/tolgee/tolgee-platform/issues/4274)) ([03ed32c](https://github.com/tolgee/tolgee-platform/commit/03ed32ca87c59f29904a68796dbfcb6116e73d98))
* report deferred usage even when a stale figure is cached ([#4273](https://github.com/tolgee/tolgee-platform/issues/4273)) ([47adb08](https://github.com/tolgee/tolgee-platform/commit/47adb0867ce9c3bec9e0370dcbc8aef6d02ff056))
* show comment mentions only for people who can be mentioned in the project ([#4289](https://github.com/tolgee/tolgee-platform/issues/4289)) ([5a4891d](https://github.com/tolgee/tolgee-platform/commit/5a4891d2144243a9bd02a0ea9ca400e30469cdb7))

## [3.270.10](https://github.com/tolgee/tolgee-platform/compare/v3.270.9...v3.270.10) (2027-01-01)


### Bug Fixes

* rate limit credential, token, sign-up and invitation endpoints ([#4287](https://github.com/tolgee/tolgee-platform/issues/4287)) ([e540175](https://github.com/tolgee/tolgee-platform/commit/e540175c9ebd7a6602e5503d3e4d89e72f1a0483))

## [3.270.9](https://github.com/tolgee/tolgee-platform/compare/v3.270.8...v3.270.9) (2027-01-01)


### Bug Fixes

* serve stored images with a fixed content type ([#4284](https://github.com/tolgee/tolgee-platform/issues/4284)) ([42622f5](https://github.com/tolgee/tolgee-platform/commit/42622f5e1d2f4ae12e1d27035c27adee3e6de1ff))

## [3.270.8](https://github.com/tolgee/tolgee-platform/compare/v3.270.7...v3.270.8) (2027-01-01)


### Bug Fixes

* respect API credential scopes when uploading images ([#4283](https://github.com/tolgee/tolgee-platform/issues/4283)) ([c7752b1](https://github.com/tolgee/tolgee-platform/commit/c7752b108adee4fd5dd4b188349eafa999ac7dbb))

## [3.270.7](https://github.com/tolgee/tolgee-platform/compare/v3.270.6...v3.270.7) (2027-01-01)


### Bug Fixes

* allow sorting lists only by properties the endpoint offers ([#4281](https://github.com/tolgee/tolgee-platform/issues/4281)) ([b30e6b8](https://github.com/tolgee/tolgee-platform/commit/b30e6b8f794e5d3ed2e924be943ddb7e9ea6fede))

## [3.270.6](https://github.com/tolgee/tolgee-platform/compare/v3.270.5...v3.270.6) (2026-12-31)


### Bug Fixes

* respect language permissions in live updates ([#4266](https://github.com/tolgee/tolgee-platform/issues/4266)) ([ae929d9](https://github.com/tolgee/tolgee-platform/commit/ae929d982cc4914c3bf1acf643b656388e7b4d32))

## [3.270.5](https://github.com/tolgee/tolgee-platform/compare/v3.270.4...v3.270.5) (2026-12-31)


### Bug Fixes

* accept only ASCII email addresses ([#4267](https://github.com/tolgee/tolgee-platform/issues/4267)) ([a7c379d](https://github.com/tolgee/tolgee-platform/commit/a7c379dfe2ae3555a8485c423f34853c53047edf))
* adjust permissions consistently when a language is deleted ([#4268](https://github.com/tolgee/tolgee-platform/issues/4268)) ([116d254](https://github.com/tolgee/tolgee-platform/commit/116d254dc81bbb02a3ef5ec8bf9b692c1079275c))
* enable secured image retrieval by default ([#4271](https://github.com/tolgee/tolgee-platform/issues/4271)) ([c9c63e0](https://github.com/tolgee/tolgee-platform/commit/c9c63e0a50043307bf247596d1339b3ca5a71ac8))
* tighten S3 key handling in project content storages ([#4270](https://github.com/tolgee/tolgee-platform/issues/4270)) ([81d8753](https://github.com/tolgee/tolgee-platform/commit/81d8753ca83b0f771d2502b96851a0617a5d5f34))
* use the secure random source for generated webhook secrets and image names ([#4269](https://github.com/tolgee/tolgee-platform/issues/4269)) ([2f76fa8](https://github.com/tolgee/tolgee-platform/commit/2f76fa80042fab5d82ec6a35b3f47c43e7bdb1b9))

## [3.270.4](https://github.com/tolgee/tolgee-platform/compare/v3.270.3...v3.270.4) (2026-12-31)


### Bug Fixes

* limit AI prompt templates to the prompt variables ([#4264](https://github.com/tolgee/tolgee-platform/issues/4264)) ([f73718e](https://github.com/tolgee/tolgee-platform/commit/f73718e424ef1bc953a0755ffa3580f2872a07b5))
* tighten language permission checks ([#4262](https://github.com/tolgee/tolgee-platform/issues/4262)) ([71df35c](https://github.com/tolgee/tolgee-platform/commit/71df35c4e657b6dae9fc0a9c46c26369a13a47e5))
* tighten language permission checks on QA issues ([#4261](https://github.com/tolgee/tolgee-platform/issues/4261)) ([ca8ca45](https://github.com/tolgee/tolgee-platform/commit/ca8ca453e54b4615b4bd7799089bcb1400095e58))
* tighten password reset email handling ([#4263](https://github.com/tolgee/tolgee-platform/issues/4263)) ([7540acd](https://github.com/tolgee/tolgee-platform/commit/7540acd292b9e8fbe0f289e8d4c2c6c57cdbd747))
* tighten the scopes granted by prompt editing ([#4265](https://github.com/tolgee/tolgee-platform/issues/4265)) ([df986a9](https://github.com/tolgee/tolgee-platform/commit/df986a9a8f6ac2f868321d5f3d10de3f8b5ee12f))

## [3.270.3](https://github.com/tolgee/tolgee-platform/compare/v3.270.2...v3.270.3) (2026-12-30)


### Bug Fixes

* tighten permission checks on key and translation endpoints ([#4259](https://github.com/tolgee/tolgee-platform/issues/4259)) ([7c44664](https://github.com/tolgee/tolgee-platform/commit/7c44664575277a6f8cdc9395b57eed0fdda485ba))
* tighten permission checks on translation comments ([#4260](https://github.com/tolgee/tolgee-platform/issues/4260)) ([6e00d8f](https://github.com/tolgee/tolgee-platform/commit/6e00d8f12176b8dd779a31fdb6d780e3e4126de4))

## [3.270.2](https://github.com/tolgee/tolgee-platform/compare/v3.270.1...v3.270.2) (2026-12-29)


### Bug Fixes

* bump Apache HttpClient to 5.6.6 to patch Snyk-reported vulnerabilities ([#4256](https://github.com/tolgee/tolgee-platform/issues/4256)) ([ef15b5d](https://github.com/tolgee/tolgee-platform/commit/ef15b5da3c349f34d480a7f5007ef170efdaf120))

## [3.270.1](https://github.com/tolgee/tolgee-platform/compare/v3.270.0...v3.270.1) (2026-12-29)


### Bug Fixes

* preserve literal hashes in Gettext comments ([#4254](https://github.com/tolgee/tolgee-platform/issues/4254)) ([3375e73](https://github.com/tolgee/tolgee-platform/commit/3375e734dd25f0a485d9b4f0090d227a4d7385ff)), closes [#4126](https://github.com/tolgee/tolgee-platform/issues/4126) [#123](https://github.com/tolgee/tolgee-platform/issues/123) [#1](https://github.com/tolgee/tolgee-platform/issues/1) [#1](https://github.com/tolgee/tolgee-platform/issues/1) [#1](https://github.com/tolgee/tolgee-platform/issues/1)

# [3.270.0](https://github.com/tolgee/tolgee-platform/compare/v3.269.5...v3.270.0) (2026-12-28)


### Features

* reuse AI review scores, keep approvals, and review existing translations only as a batch operation ([#4208](https://github.com/tolgee/tolgee-platform/issues/4208)) ([7cc78ec](https://github.com/tolgee/tolgee-platform/commit/7cc78ecfd990b1f22645695bf6a79ae7ecbe2466)), closes [#4166](https://github.com/tolgee/tolgee-platform/issues/4166) [#4167](https://github.com/tolgee/tolgee-platform/issues/4167) [#4168](https://github.com/tolgee/tolgee-platform/issues/4168) [#4169](https://github.com/tolgee/tolgee-platform/issues/4169) [#4168](https://github.com/tolgee/tolgee-platform/issues/4168) [#4169](https://github.com/tolgee/tolgee-platform/issues/4169) [#4167](https://github.com/tolgee/tolgee-platform/issues/4167) [#4166](https://github.com/tolgee/tolgee-platform/issues/4166) [tolgee/billing#373](https://github.com/tolgee/billing/issues/373) [tolgee/documentation#1168](https://github.com/tolgee/documentation/issues/1168) [#4168](https://github.com/tolgee/tolgee-platform/issues/4168) [#4169](https://github.com/tolgee/tolgee-platform/issues/4169) [#4167](https://github.com/tolgee/tolgee-platform/issues/4167) [#4166](https://github.com/tolgee/tolgee-platform/issues/4166)

## [3.269.5](https://github.com/tolgee/tolgee-platform/compare/v3.269.4...v3.269.5) (2026-12-28)


### Bug Fixes

* retry notification emails later when the SMTP server is busy ([#4249](https://github.com/tolgee/tolgee-platform/issues/4249)) ([906ab4b](https://github.com/tolgee/tolgee-platform/commit/906ab4b83c4d3393b095b119c7a18a3abb4b51b8))

## [3.269.4](https://github.com/tolgee/tolgee-platform/compare/v3.269.3...v3.269.4) (2026-12-23)


### Bug Fixes

* show the right counts and entities in the activity log ([#4240](https://github.com/tolgee/tolgee-platform/issues/4240)) ([af394a5](https://github.com/tolgee/tolgee-platform/commit/af394a5d611c0ac0a5152ca8769ff24637ed2ec1))

## [3.269.3](https://github.com/tolgee/tolgee-platform/compare/v3.269.2...v3.269.3) (2026-12-23)


### Bug Fixes

* bump Spring Boot to 4.2.1 to patch Snyk-reported vulnerabilities ([#4222](https://github.com/tolgee/tolgee-platform/issues/4222)) ([75e322d](https://github.com/tolgee/tolgee-platform/commit/75e322da1712742e4c7ccef9344cab4038ae55fe)), closes [tolgee/billing#369](https://github.com/tolgee/billing/issues/369)

## [3.269.2](https://github.com/tolgee/tolgee-platform/compare/v3.269.1...v3.269.2) (2026-12-23)


### Performance Improvements

* make the complex tag operation scale to large projects ([#4239](https://github.com/tolgee/tolgee-platform/issues/4239)) ([4aeb2c9](https://github.com/tolgee/tolgee-platform/commit/4aeb2c9a551fa7aa7798d63cd461aa3bd30e3585))

## [3.269.1](https://github.com/tolgee/tolgee-platform/compare/v3.269.0...v3.269.1) (2026-12-23)


### Bug Fixes

* auto-translate keys created through the MCP create_keys tool ([#4236](https://github.com/tolgee/tolgee-platform/issues/4236)) ([3e75406](https://github.com/tolgee/tolgee-platform/commit/3e75406aa2bfae2c139c013622b6b434c5981f94))

# [3.269.0](https://github.com/tolgee/tolgee-platform/compare/v3.268.2...v3.269.0) (2026-12-22)


### Features

* tell users without permission who to ask when a list is empty ([#4136](https://github.com/tolgee/tolgee-platform/issues/4136)) ([f2540f6](https://github.com/tolgee/tolgee-platform/commit/f2540f681d3fde59088649e10f168cbdee99d99f)), closes [#4066](https://github.com/tolgee/tolgee-platform/issues/4066)

## [3.268.2](https://github.com/tolgee/tolgee-platform/compare/v3.268.1...v3.268.2) (2026-12-22)


### Bug Fixes

* accept the ellipsis character in the punctuation QA check ([#4206](https://github.com/tolgee/tolgee-platform/issues/4206)) ([43e37c9](https://github.com/tolgee/tolgee-platform/commit/43e37c938ea779f805fd53fbe71d23c4dcbdfe69)), closes [#4125](https://github.com/tolgee/tolgee-platform/issues/4125)

## [3.268.1](https://github.com/tolgee/tolgee-platform/compare/v3.268.0...v3.268.1) (2026-12-22)


### Bug Fixes

* pin DNS for content storage Azure client ([#4230](https://github.com/tolgee/tolgee-platform/issues/4230)) ([27f55ba](https://github.com/tolgee/tolgee-platform/commit/27f55ba90bd79cb4aba8c4a5d0877d2bf2516660)), closes [#4049](https://github.com/tolgee/tolgee-platform/issues/4049)

# [3.268.0](https://github.com/tolgee/tolgee-platform/compare/v3.267.5...v3.268.0) (2026-12-22)


### Features

* expire password reset and e-mail verification links, allow cancelling a pending e-mail change ([#4225](https://github.com/tolgee/tolgee-platform/issues/4225)) ([f9b4641](https://github.com/tolgee/tolgee-platform/commit/f9b46414edc810842fbf4b1772e0b32d62bc5271))

## [3.267.5](https://github.com/tolgee/tolgee-platform/compare/v3.267.4...v3.267.5) (2026-12-21)


### Bug Fixes

* accept only PNG, JPEG and GIF content in image uploads ([#4227](https://github.com/tolgee/tolgee-platform/issues/4227)) ([e50a281](https://github.com/tolgee/tolgee-platform/commit/e50a281203a1cd30552138e97e322e79c6504340))
* answer not-found consistently for projects and organizations that cannot be resolved ([#4231](https://github.com/tolgee/tolgee-platform/issues/4231)) ([ec66915](https://github.com/tolgee/tolgee-platform/commit/ec66915e7369a3b1e52a972795c036398bdf3e89))
* subscribe a project to Slack only through a workspace of its own organization ([#4223](https://github.com/tolgee/tolgee-platform/issues/4223)) ([45aed0f](https://github.com/tolgee/tolgee-platform/commit/45aed0fb00dc268f84b179a535dabe2fc8302012))

## [3.267.4](https://github.com/tolgee/tolgee-platform/compare/v3.267.3...v3.267.4) (2026-12-21)


### Bug Fixes

* count AI playground batch preview against MT credits ([#4228](https://github.com/tolgee/tolgee-platform/issues/4228)) ([aacfa2f](https://github.com/tolgee/tolgee-platform/commit/aacfa2fba193dbccf58650a9f6384d808e948588))
* only the owner of a project API key can regenerate it ([#4232](https://github.com/tolgee/tolgee-platform/issues/4232)) ([323e131](https://github.com/tolgee/tolgee-platform/commit/323e1314673723c1973990527e0fb5dc03a2441e))
* return invitation code and accept link only to users who can manage members ([#4229](https://github.com/tolgee/tolgee-platform/issues/4229)) ([7e808f0](https://github.com/tolgee/tolgee-platform/commit/7e808f0ec45101f11cf06f9e499e7b694cb1f05a))
* treat 0.0.0.0/8 as a reserved range in URL validation ([#4224](https://github.com/tolgee/tolgee-platform/issues/4224)) ([de47236](https://github.com/tolgee/tolgee-platform/commit/de47236785054c6194554349a9dd220d20ebbfa1))

## [3.267.3](https://github.com/tolgee/tolgee-platform/compare/v3.267.2...v3.267.3) (2026-12-21)


### Bug Fixes

* evict cached organization data when an organization is saved or its avatar changes ([#4055](https://github.com/tolgee/tolgee-platform/issues/4055)) ([e64aa15](https://github.com/tolgee/tolgee-platform/commit/e64aa15aa0bf034778338870a3436c80a86bfac7))

## [3.267.2](https://github.com/tolgee/tolgee-platform/compare/v3.267.1...v3.267.2) (2026-12-21)


### Bug Fixes

* decode uploaded images at reduced size so huge screenshots don't exhaust memory ([#4044](https://github.com/tolgee/tolgee-platform/issues/4044)) ([3a5439a](https://github.com/tolgee/tolgee-platform/commit/3a5439a9ae43f4b424f2a3925f6bb17b31c4fcd5)), closes [tolgee/figma-plugin#108](https://github.com/tolgee/figma-plugin/issues/108)

## [3.267.1](https://github.com/tolgee/tolgee-platform/compare/v3.267.0...v3.267.1) (2026-12-21)


### Bug Fixes

* never return stored LLM provider API keys and SSO client secrets ([#4220](https://github.com/tolgee/tolgee-platform/issues/4220)) ([b4c62ee](https://github.com/tolgee/tolgee-platform/commit/b4c62ee0ce9f01a38081d7712711717567cd34ae))

# [3.267.0](https://github.com/tolgee/tolgee-platform/compare/v3.266.1...v3.267.0) (2026-12-19)


### Features

* notifications about work waiting for you ([#4149](https://github.com/tolgee/tolgee-platform/issues/4149)) ([b63098a](https://github.com/tolgee/tolgee-platform/commit/b63098a28531e88f07746c8d573d6800429c7f94)), closes [#3292](https://github.com/tolgee/tolgee-platform/issues/3292)

## [3.266.1](https://github.com/tolgee/tolgee-platform/compare/v3.266.0...v3.266.1) (2026-12-18)


### Bug Fixes

* reject negative CIDR prefixes in IP range properties ([#4218](https://github.com/tolgee/tolgee-platform/issues/4218)) ([8a0d57e](https://github.com/tolgee/tolgee-platform/commit/8a0d57e5db3c451d346f16fa15cd01c2c1549dc4)), closes [#4216](https://github.com/tolgee/tolgee-platform/issues/4216)

# [3.266.0](https://github.com/tolgee/tolgee-platform/compare/v3.265.0...v3.266.0) (2026-12-18)


### Features

* let owners change the MT credits spending limit from the limit popover ([#4141](https://github.com/tolgee/tolgee-platform/issues/4141)) ([e42b306](https://github.com/tolgee/tolgee-platform/commit/e42b306ed5f37ddefc97c4db5fdbf6b1b9b74c75))

# [3.265.0](https://github.com/tolgee/tolgee-platform/compare/v3.264.0...v3.265.0) (2026-12-18)


### Bug Fixes

* accept only personal access tokens on notification, user task and organization endpoints ([#4209](https://github.com/tolgee/tolgee-platform/issues/4209)) ([1d05380](https://github.com/tolgee/tolgee-platform/commit/1d05380fca050a3cb9d8cb6d2cc2f2ab83e7109a))


### Features

* restrict admin access to allowed IP addresses ([#4216](https://github.com/tolgee/tolgee-platform/issues/4216)) ([98b39e0](https://github.com/tolgee/tolgee-platform/commit/98b39e02dbfa786bd4a978239209734747eaae58))

# [3.264.0](https://github.com/tolgee/tolgee-platform/compare/v3.263.1...v3.264.0) (2026-12-18)


### Bug Fixes

* allow only the import author to access import languages ([a5492f7](https://github.com/tolgee/tolgee-platform/commit/a5492f74e656e2e014d5a9cfd68e3c65da03a081))
* check language view permission when reading or pairing import languages ([82bdf8c](https://github.com/tolgee/tolgee-platform/commit/82bdf8c17f43c914e437898b98a71d7ccc89415b))


### Features

* authentication audit log, revocable sessions and session management ([#3839](https://github.com/tolgee/tolgee-platform/issues/3839)) ([3b5637a](https://github.com/tolgee/tolgee-platform/commit/3b5637a4cb966cdfe976389069c35dad4a569069))

## [3.263.1](https://github.com/tolgee/tolgee-platform/compare/v3.263.0...v3.263.1) (2026-12-17)


### Bug Fixes

* self-hosted key and user changes keep working while the licence server is down ([#4210](https://github.com/tolgee/tolgee-platform/issues/4210)) ([d3d4367](https://github.com/tolgee/tolgee-platform/commit/d3d4367c8e6ba0acca2f9c2aebb83bcadacf8365))

# [3.263.0](https://github.com/tolgee/tolgee-platform/compare/v3.262.0...v3.263.0) (2026-12-17)


### Features

* show the full source text while editing a translation ([#4214](https://github.com/tolgee/tolgee-platform/issues/4214)) ([74fcd60](https://github.com/tolgee/tolgee-platform/commit/74fcd603321ba934d6ffc58d370e45504a152685))

# [3.262.0](https://github.com/tolgee/tolgee-platform/compare/v3.261.0...v3.262.0) (2026-12-17)


### Bug Fixes

* release the email message rendering and verification code fixes ([#4211](https://github.com/tolgee/tolgee-platform/issues/4211)) ([39d2852](https://github.com/tolgee/tolgee-platform/commit/39d2852137951bc4746481d28aafcb5d112be241))
* render the library Storybook with the app theme, and add Foundations pages ([#4202](https://github.com/tolgee/tolgee-platform/issues/4202)) ([43a1f30](https://github.com/tolgee/tolgee-platform/commit/43a1f3025cab57d7768c08f67440d1eabe2e6240)), closes [#3812](https://github.com/tolgee/tolgee-platform/issues/3812)


### Features

* move icons and illustrations into the library, and show the sleepy mouse in every empty list ([#4207](https://github.com/tolgee/tolgee-platform/issues/4207)) ([5a99354](https://github.com/tolgee/tolgee-platform/commit/5a99354402c54edd140316a4081fe8475f3a466e)), closes [#4202](https://github.com/tolgee/tolgee-platform/issues/4202) [#4202](https://github.com/tolgee/tolgee-platform/issues/4202)

# [3.261.0](https://github.com/tolgee/tolgee-platform/compare/v3.260.4...v3.261.0) (2026-12-15)


### Features

* allow email plus-aliases at sign-up for configured domains ([#4205](https://github.com/tolgee/tolgee-platform/issues/4205)) ([a129794](https://github.com/tolgee/tolgee-platform/commit/a129794c8728f35d71911bc72802ccaebce73559))

## [3.260.4](https://github.com/tolgee/tolgee-platform/compare/v3.260.3...v3.260.4) (2026-12-15)


### Bug Fixes

* import .properties values as written ([#4201](https://github.com/tolgee/tolgee-platform/issues/4201)) ([444a4ca](https://github.com/tolgee/tolgee-platform/commit/444a4ca87d206b134c192d6e33194a0d7ec0f496))

## [3.260.3](https://github.com/tolgee/tolgee-platform/compare/v3.260.2...v3.260.3) (2026-12-14)


### Bug Fixes

* export plain named arguments as %(name)s in Python percent format ([#4192](https://github.com/tolgee/tolgee-platform/issues/4192)) ([4f328c3](https://github.com/tolgee/tolgee-platform/commit/4f328c35fb28c0705c867e169c04c53a290e616c)), closes [#3860](https://github.com/tolgee/tolgee-platform/issues/3860)

## [3.260.2](https://github.com/tolgee/tolgee-platform/compare/v3.260.1...v3.260.2) (2026-12-14)


### Bug Fixes

* format dates by the browser's regional variant of the UI language ([#4190](https://github.com/tolgee/tolgee-platform/issues/4190)) ([810d984](https://github.com/tolgee/tolgee-platform/commit/810d984bc049cfe96fd11c2a5f4ed5ef75413a49)), closes [#3501](https://github.com/tolgee/tolgee-platform/issues/3501)

## [3.260.1](https://github.com/tolgee/tolgee-platform/compare/v3.260.0...v3.260.1) (2026-12-14)


### Bug Fixes

* translation cell jumps on first hover ([#4196](https://github.com/tolgee/tolgee-platform/issues/4196)) ([9968943](https://github.com/tolgee/tolgee-platform/commit/99689436e0179de4ea0446a4ce56611c730bb04d))

# [3.260.0](https://github.com/tolgee/tolgee-platform/compare/v3.259.0...v3.260.0) (2026-12-13)


### Features

* MCP tools for glossaries, descriptions and project creation with OAuth organization scopes ([#4187](https://github.com/tolgee/tolgee-platform/issues/4187)) ([5715b91](https://github.com/tolgee/tolgee-platform/commit/5715b910cacca721392ac33e2e8c8a5ca4237ede)), closes [#4144](https://github.com/tolgee/tolgee-platform/issues/4144)

# [3.259.0](https://github.com/tolgee/tolgee-platform/compare/v3.258.0...v3.259.0) (2026-12-12)


### Features

* MCP tools declare an output schema and return structured content ([#4186](https://github.com/tolgee/tolgee-platform/issues/4186)) ([03d3b80](https://github.com/tolgee/tolgee-platform/commit/03d3b8082b55283e849a8160ecc5196ba4605f49)), closes [#4159](https://github.com/tolgee/tolgee-platform/issues/4159) [#4159](https://github.com/tolgee/tolgee-platform/issues/4159)
* show where OAuth access goes on the consent screen and treat common AI agents as verified ([#4181](https://github.com/tolgee/tolgee-platform/issues/4181)) ([a9f5f7d](https://github.com/tolgee/tolgee-platform/commit/a9f5f7d4682b411a8a17f9a2280900c67e0ddf6c))

# [3.258.0](https://github.com/tolgee/tolgee-platform/compare/v3.257.1...v3.258.0) (2026-12-11)


### Features

* MCP keys with context, tag tools and a linguist endpoint ([#4159](https://github.com/tolgee/tolgee-platform/issues/4159)) ([dd8d711](https://github.com/tolgee/tolgee-platform/commit/dd8d71119765842974fc7ed34589bb3593f160e7)), closes [#4154](https://github.com/tolgee/tolgee-platform/issues/4154) [#3574](https://github.com/tolgee/tolgee-platform/issues/3574) [#4180](https://github.com/tolgee/tolgee-platform/issues/4180)

## [3.257.1](https://github.com/tolgee/tolgee-platform/compare/v3.257.0...v3.257.1) (2026-12-11)


### Bug Fixes

* add key descriptions and glossary checks to the key upload guide ([#4133](https://github.com/tolgee/tolgee-platform/issues/4133)) ([9b18eb3](https://github.com/tolgee/tolgee-platform/commit/9b18eb36059764bc6fcb21630b18e2f879c90d45))

# [3.257.0](https://github.com/tolgee/tolgee-platform/compare/v3.256.5...v3.257.0) (2026-12-11)


### Bug Fixes

* require protected-branch permission in batch jobs, imports, trash and auto-translation ([#4158](https://github.com/tolgee/tolgee-platform/issues/4158)) ([d0e53f9](https://github.com/tolgee/tolgee-platform/commit/d0e53f934d87085b554d4690a12aa6b8548b1c1d))


### Features

* keep the passkey prompt open on outside click and bring it back sooner after a skip ([#4182](https://github.com/tolgee/tolgee-platform/issues/4182)) ([9583f5c](https://github.com/tolgee/tolgee-platform/commit/9583f5cd693ff1a5522ccf599cb832b65fe7f6ee))

## [3.256.5](https://github.com/tolgee/tolgee-platform/compare/v3.256.4...v3.256.5) (2026-12-10)


### Bug Fixes

* keep client-supplied event data from overriding PostHog attribution ([#3924](https://github.com/tolgee/tolgee-platform/issues/3924)) ([d86e1f3](https://github.com/tolgee/tolgee-platform/commit/d86e1f3cc22d2d6ad59be0b4353e71746c837c7d))

## [3.256.4](https://github.com/tolgee/tolgee-platform/compare/v3.256.3...v3.256.4) (2026-12-10)


### Bug Fixes

* tag creation race on concurrent key creation ([#3942](https://github.com/tolgee/tolgee-platform/issues/3942)) ([32cfea0](https://github.com/tolgee/tolgee-platform/commit/32cfea0c5dae2a6ca81802b984d5c882d7f9321b)), closes [#3983](https://github.com/tolgee/tolgee-platform/issues/3983) [#3983](https://github.com/tolgee/tolgee-platform/issues/3983) [#3943](https://github.com/tolgee/tolgee-platform/issues/3943)

## [3.256.3](https://github.com/tolgee/tolgee-platform/compare/v3.256.2...v3.256.3) (2026-12-10)


### Bug Fixes

* ignoring QA issues in plural variants ([#3951](https://github.com/tolgee/tolgee-platform/issues/3951)) ([1bf76c7](https://github.com/tolgee/tolgee-platform/commit/1bf76c734b96310f2eb37cc4c0947e6bd6aa4ace))

## [3.256.2](https://github.com/tolgee/tolgee-platform/compare/v3.256.1...v3.256.2) (2026-12-10)


### Bug Fixes

* import metadata of existing keys only with keys.edit permission ([#4157](https://github.com/tolgee/tolgee-platform/issues/4157)) ([2bcc6ec](https://github.com/tolgee/tolgee-platform/commit/2bcc6eccc0737fb2f38e07cbc6ac0cd51f950c8f))

## [3.256.1](https://github.com/tolgee/tolgee-platform/compare/v3.256.0...v3.256.1) (2026-12-10)


### Bug Fixes

* update outdated social links in the login footer ([#4152](https://github.com/tolgee/tolgee-platform/issues/4152)) ([7b862d7](https://github.com/tolgee/tolgee-platform/commit/7b862d7b6bdc2f87977a54d0669fc3c5722218cf))

# [3.256.0](https://github.com/tolgee/tolgee-platform/compare/v3.255.0...v3.256.0) (2026-12-10)


### Bug Fixes

* load the debugged user's organization when switching into or out of a customer account ([#3952](https://github.com/tolgee/tolgee-platform/issues/3952)) ([63e096f](https://github.com/tolgee/tolgee-platform/commit/63e096f6e33992a7f91a0afc7d02eae06ef01545)), closes [#3909](https://github.com/tolgee/tolgee-platform/issues/3909)
* require keys.create and language permissions when creating keys via translations endpoint, and state permission when setting outdated flag ([#4155](https://github.com/tolgee/tolgee-platform/issues/4155)) ([8468d4f](https://github.com/tolgee/tolgee-platform/commit/8468d4f61d7fb8836c7c52a010de1a286632dc8c))
* treat empty key description as no description ([#4143](https://github.com/tolgee/tolgee-platform/issues/4143)) ([397d184](https://github.com/tolgee/tolgee-platform/commit/397d18495ca5e0e0cf92ed0a014218697491c02c)), closes [#4120](https://github.com/tolgee/tolgee-platform/issues/4120)


### Features

* open a project section from a universal link ([#4153](https://github.com/tolgee/tolgee-platform/issues/4153)) ([ce782d9](https://github.com/tolgee/tolgee-platform/commit/ce782d90e2fcc9d2965320f49d62c1ace8b5272e))

# [3.255.0](https://github.com/tolgee/tolgee-platform/compare/v3.254.2...v3.255.0) (2026-12-09)


### Features

* sign in with a passkey ([#4113](https://github.com/tolgee/tolgee-platform/issues/4113)) ([7ce0a05](https://github.com/tolgee/tolgee-platform/commit/7ce0a05d12f4c3f62e7ed42b4dd86fdfcdfd96da))

## [3.254.2](https://github.com/tolgee/tolgee-platform/compare/v3.254.1...v3.254.2) (2026-12-08)


### Bug Fixes

* open projects from the project list in a new tab on middle click ([#4138](https://github.com/tolgee/tolgee-platform/issues/4138)) ([7f8a879](https://github.com/tolgee/tolgee-platform/commit/7f8a8799ec9a356c393f1242f50ecacc25cd0c75))

## [3.254.1](https://github.com/tolgee/tolgee-platform/compare/v3.254.0...v3.254.1) (2026-12-07)


### Bug Fixes

* bump vite, cross-spawn and websocket-driver in webapp ([#4137](https://github.com/tolgee/tolgee-platform/issues/4137)) ([3485128](https://github.com/tolgee/tolgee-platform/commit/34851286b0cf15223d3c1d13219083d57939550c))

# [3.254.0](https://github.com/tolgee/tolgee-platform/compare/v3.253.1...v3.254.0) (2026-12-07)


### Features

* make the rerun QA checks batch operation available to all users ([#4135](https://github.com/tolgee/tolgee-platform/issues/4135)) ([6a5d552](https://github.com/tolgee/tolgee-platform/commit/6a5d55272fd5f6eab7d94177b62ddf83430b226c)), closes [#3703](https://github.com/tolgee/tolgee-platform/issues/3703)

## [3.253.1](https://github.com/tolgee/tolgee-platform/compare/v3.253.0...v3.253.1) (2026-12-04)


### Bug Fixes

* use plurals for count-dependent texts ([#4116](https://github.com/tolgee/tolgee-platform/issues/4116)) ([1e52b11](https://github.com/tolgee/tolgee-platform/commit/1e52b119f413371de639fd0b1768b14072292880)), closes [tolgee/billing#360](https://github.com/tolgee/billing/issues/360)

# [3.253.0](https://github.com/tolgee/tolgee-platform/compare/v3.252.1...v3.253.0) (2026-12-04)


### Features

* replace the community "Mark as shared" switch with an "I did it" button ([#4118](https://github.com/tolgee/tolgee-platform/issues/4118)) ([9417139](https://github.com/tolgee/tolgee-platform/commit/94171395584d3a75386b3b3404b979347e4c5b19))

## [3.252.1](https://github.com/tolgee/tolgee-platform/compare/v3.252.0...v3.252.1) (2026-12-03)


### Bug Fixes

* keep Slack key messages within the 100 attachment limit ([#4039](https://github.com/tolgee/tolgee-platform/issues/4039)) ([ed82993](https://github.com/tolgee/tolgee-platform/commit/ed82993a1a04dc8b8fc099345c899c99c813018b)), closes [#3953](https://github.com/tolgee/tolgee-platform/issues/3953)

# [3.252.0](https://github.com/tolgee/tolgee-platform/compare/v3.251.1...v3.252.0) (2026-12-03)


### Features

* insert glossary terms at the cursor and show their source glossary ([#4117](https://github.com/tolgee/tolgee-platform/issues/4117)) ([d1afe10](https://github.com/tolgee/tolgee-platform/commit/d1afe1067e4f8def8425892ce79f85cbecba27d6))

## [3.251.1](https://github.com/tolgee/tolgee-platform/compare/v3.251.0...v3.251.1) (2026-12-03)


### Bug Fixes

* Anthropic provider gets a thinking setting ([#4065](https://github.com/tolgee/tolgee-platform/issues/4065)) ([2f5bdca](https://github.com/tolgee/tolgee-platform/commit/2f5bdca293756bb2e3809d3eb9bffe9613ac43d2))

# [3.251.0](https://github.com/tolgee/tolgee-platform/compare/v3.250.1...v3.251.0) (2026-12-02)


### Features

* filter auto-translated keys by translation memory or machine translation ([#4009](https://github.com/tolgee/tolgee-platform/issues/4009)) ([45933a2](https://github.com/tolgee/tolgee-platform/commit/45933a2e88b572bd13b6f2e80eb5266ade9c7d2c)), closes [#4005](https://github.com/tolgee/tolgee-platform/issues/4005)

## [3.250.1](https://github.com/tolgee/tolgee-platform/compare/v3.250.0...v3.250.1) (2026-12-01)


### Bug Fixes

* transaction-scoped isolation and REPEATABLE READ retries so QA checks stop reverting auto-translations ([#3979](https://github.com/tolgee/tolgee-platform/issues/3979)) ([7390e49](https://github.com/tolgee/tolgee-platform/commit/7390e49e040b795105eb2125ae8cd4da181985e0))

# [3.250.0](https://github.com/tolgee/tolgee-platform/compare/v3.249.4...v3.250.0) (2026-12-01)


### Features

* show free plan note for open-source community projects ([#4110](https://github.com/tolgee/tolgee-platform/issues/4110)) ([8bb9a07](https://github.com/tolgee/tolgee-platform/commit/8bb9a0756490b1df26fc17ca68328dba2f468ac4))

## [3.249.4](https://github.com/tolgee/tolgee-platform/compare/v3.249.3...v3.249.4) (2026-12-01)


### Bug Fixes

* show the disabled switch tooltip right below the switch ([#4112](https://github.com/tolgee/tolgee-platform/issues/4112)) ([cb88979](https://github.com/tolgee/tolgee-platform/commit/cb88979aacc4f8ead26263c7ca4f09910d501680)), closes [#4108](https://github.com/tolgee/tolgee-platform/issues/4108)

## [3.249.3](https://github.com/tolgee/tolgee-platform/compare/v3.249.2...v3.249.3) (2026-12-01)


### Bug Fixes

* rework project properties access ([#3424](https://github.com/tolgee/tolgee-platform/issues/3424)) ([3b47898](https://github.com/tolgee/tolgee-platform/commit/3b4789853c1f9dcb44743d98ff34b9e48afd32dd))

## [3.249.2](https://github.com/tolgee/tolgee-platform/compare/v3.249.1...v3.249.2) (2026-11-30)


### Bug Fixes

* grey out project settings switches the user cannot change ([#4108](https://github.com/tolgee/tolgee-platform/issues/4108)) ([910269b](https://github.com/tolgee/tolgee-platform/commit/910269bd8f700e5f0af910edecc91fcf8bd9bd33))
* make glossary term hover visible in dark theme ([#4109](https://github.com/tolgee/tolgee-platform/issues/4109)) ([c247aad](https://github.com/tolgee/tolgee-platform/commit/c247aad14ea2a40a746baab0a3c3fc6c19feab67))

## [3.249.1](https://github.com/tolgee/tolgee-platform/compare/v3.249.0...v3.249.1) (2026-11-30)


### Bug Fixes

* ask for re-authentication before sensitive operations less often ([#4106](https://github.com/tolgee/tolgee-platform/issues/4106)) ([641beda](https://github.com/tolgee/tolgee-platform/commit/641beda9ab42d5dca2ab4ddbabb2e7c5c2bae1a8))
* keep organization-bound data in its organization when a project is transferred ([#4054](https://github.com/tolgee/tolgee-platform/issues/4054)) ([2110d2b](https://github.com/tolgee/tolgee-platform/commit/2110d2b0cee1a0eddb5e58456b1ae624be655abd))
* record only the host of a webhook URL in activity ([#4058](https://github.com/tolgee/tolgee-platform/issues/4058)) ([c8bf938](https://github.com/tolgee/tolgee-platform/commit/c8bf9388aa0222aa7305f8c36e785b2f7af00bb1))

# [3.249.0](https://github.com/tolgee/tolgee-platform/compare/v3.248.5...v3.249.0) (2026-11-30)


### Features

* search translation comments with the comment: qualifier ([#4038](https://github.com/tolgee/tolgee-platform/issues/4038)) ([9296f30](https://github.com/tolgee/tolgee-platform/commit/9296f302911ef8521949e34c800c69c4f1d8f286)), closes [#4033](https://github.com/tolgee/tolgee-platform/issues/4033)

## [3.248.5](https://github.com/tolgee/tolgee-platform/compare/v3.248.4...v3.248.5) (2026-11-30)


### Bug Fixes

* speed up translation memory lookup for long texts ([#4105](https://github.com/tolgee/tolgee-platform/issues/4105)) ([98c812b](https://github.com/tolgee/tolgee-platform/commit/98c812b740d7aa13de1ea47bfe77b08013ae664e)), closes [#4099](https://github.com/tolgee/tolgee-platform/issues/4099) [#4098](https://github.com/tolgee/tolgee-platform/issues/4098) [#4099](https://github.com/tolgee/tolgee-platform/issues/4099)

## [3.248.4](https://github.com/tolgee/tolgee-platform/compare/v3.248.3...v3.248.4) (2026-11-30)


### Performance Improvements

* make batch operations scale to millions of keys ([#3983](https://github.com/tolgee/tolgee-platform/issues/3983)) ([f43e1b3](https://github.com/tolgee/tolgee-platform/commit/f43e1b38883c5aca0d2061b09d24c8e83ba50b17))

## [3.248.3](https://github.com/tolgee/tolgee-platform/compare/v3.248.2...v3.248.3) (2026-11-30)


### Bug Fixes

* machine translation suggestions missing for long texts ([#4104](https://github.com/tolgee/tolgee-platform/issues/4104)) ([08d90ea](https://github.com/tolgee/tolgee-platform/commit/08d90ea319dff3ff90162ca8c21d1a9c40925236))

## [3.248.2](https://github.com/tolgee/tolgee-platform/compare/v3.248.1...v3.248.2) (2026-11-30)


### Bug Fixes

* keep browser back and forward working after opening a lazily loaded page ([#4084](https://github.com/tolgee/tolgee-platform/issues/4084)) ([1c3388a](https://github.com/tolgee/tolgee-platform/commit/1c3388a6951912b7009fdcc7dceba4a17bc34e47))
* let "All languages" unselect every language on the contributions page ([#4077](https://github.com/tolgee/tolgee-platform/issues/4077)) ([aa29008](https://github.com/tolgee/tolgee-platform/commit/aa290089bd0a0b49dcf32dd57e9c4ce2896bbd59))
* offer every year since the start in the community contribution year selectors ([#4074](https://github.com/tolgee/tolgee-platform/issues/4074)) ([fba0287](https://github.com/tolgee/tolgee-platform/commit/fba0287316739b39f5a265b1d832a8791e87f24e))
* show the community badge over the project logo in the project list ([#4075](https://github.com/tolgee/tolgee-platform/issues/4075)) ([13556f5](https://github.com/tolgee/tolgee-platform/commit/13556f5e6985d70f29916636384eb2593d5898c8))
* show the community profile's languages like the contributor card, first five and +N ([#4073](https://github.com/tolgee/tolgee-platform/issues/4073)) ([fe48770](https://github.com/tolgee/tolgee-platform/commit/fe48770baf16afebd18395244cd363cfe7e8d5e3))
* show the contributor card when hovering a top contributor on the community page ([#4076](https://github.com/tolgee/tolgee-platform/issues/4076)) ([0a9e974](https://github.com/tolgee/tolgee-platform/commit/0a9e9744a55f1883591228c9d2128845d52ed0c7))

## [3.248.1](https://github.com/tolgee/tolgee-platform/compare/v3.248.0...v3.248.1) (2026-11-27)


### Bug Fixes

* describe the export response as binary in the API spec ([#4078](https://github.com/tolgee/tolgee-platform/issues/4078)) ([31a4061](https://github.com/tolgee/tolgee-platform/commit/31a4061a93aed6e3687d7d58b383eeadb3f4205e))

# [3.248.0](https://github.com/tolgee/tolgee-platform/compare/v3.247.0...v3.248.0) (2026-11-27)


### Features

* copy a translation to the clipboard from the translations view ([#4094](https://github.com/tolgee/tolgee-platform/issues/4094)) ([c4523ce](https://github.com/tolgee/tolgee-platform/commit/c4523ce02a35aa841c2c2803ed43896944363c25))

# [3.247.0](https://github.com/tolgee/tolgee-platform/compare/v3.246.5...v3.247.0) (2026-11-27)


### Bug Fixes

* language-aware QA checks to reduce false positives ([#4095](https://github.com/tolgee/tolgee-platform/issues/4095)) ([66f1c44](https://github.com/tolgee/tolgee-platform/commit/66f1c4426888cea4144ad7590f1f356de5a74720)), closes [#4080](https://github.com/tolgee/tolgee-platform/issues/4080)


### Features

* hidden features (404 when missing, hidden in limited views) ([#4062](https://github.com/tolgee/tolgee-platform/issues/4062)) ([cceec82](https://github.com/tolgee/tolgee-platform/commit/cceec82aa6e35f5a20710f65ae25f70935644587)), closes [#3984](https://github.com/tolgee/tolgee-platform/issues/3984) [#3990](https://github.com/tolgee/tolgee-platform/issues/3990) [#3995](https://github.com/tolgee/tolgee-platform/issues/3995) [tolgee/billing#355](https://github.com/tolgee/billing/issues/355)

## [3.246.5](https://github.com/tolgee/tolgee-platform/compare/v3.246.4...v3.246.5) (2026-11-26)


### Bug Fixes

* pin DNS for content storage S3 client ([#4049](https://github.com/tolgee/tolgee-platform/issues/4049)) ([9274985](https://github.com/tolgee/tolgee-platform/commit/9274985865b63a3d0a6cd0f4ffc30e15e2bc07e3))
* treat empty export filter lists as no filter ([#4079](https://github.com/tolgee/tolgee-platform/issues/4079)) ([8a58959](https://github.com/tolgee/tolgee-platform/commit/8a5895965aaa521cf01c9e47c377c1d689dbcee4))
* use Taiwanese flag for Traditional Chinese ([#4093](https://github.com/tolgee/tolgee-platform/issues/4093)) ([e2bf080](https://github.com/tolgee/tolgee-platform/commit/e2bf0805ba1b73c808ea04c7e1841580439bc0ec)), closes [tolgee/language-util#3](https://github.com/tolgee/language-util/issues/3)

## [3.246.4](https://github.com/tolgee/tolgee-platform/compare/v3.246.3...v3.246.4) (2026-11-25)


### Bug Fixes

* allow billing's AcquisitionLinkInterceptor in the MCP coverage guard ([#4090](https://github.com/tolgee/tolgee-platform/issues/4090)) ([340595e](https://github.com/tolgee/tolgee-platform/commit/340595e2729f325089e3f63b1cabb8068e5f872d)), closes [#4086](https://github.com/tolgee/tolgee-platform/issues/4086)

## [3.246.3](https://github.com/tolgee/tolgee-platform/compare/v3.246.2...v3.246.3) (2026-11-25)


### Bug Fixes

* bump PostgreSQL JDBC driver to 42.7.15 to patch Snyk-reported vulnerabilities ([#4089](https://github.com/tolgee/tolgee-platform/issues/4089)) ([78d1012](https://github.com/tolgee/tolgee-platform/commit/78d10129cdb8f4e32dcd9c96b9b8083925583a12))

## [3.246.2](https://github.com/tolgee/tolgee-platform/compare/v3.246.1...v3.246.2) (2026-11-25)


### Bug Fixes

* bump Spring Boot to 4.1.3 to patch Snyk-reported vulnerabilities ([#4088](https://github.com/tolgee/tolgee-platform/issues/4088)) ([b458ad6](https://github.com/tolgee/tolgee-platform/commit/b458ad642098926e135f21b82a2888b5ca6f9b5c)), closes [spring-projects/spring-framework#37517](https://github.com/spring-projects/spring-framework/issues/37517)

## [3.246.1](https://github.com/tolgee/tolgee-platform/compare/v3.246.0...v3.246.1) (2026-11-24)


### Bug Fixes

* run MCP tools through facades shared with REST controllers ([#4086](https://github.com/tolgee/tolgee-platform/issues/4086)) ([65eaa48](https://github.com/tolgee/tolgee-platform/commit/65eaa480f1fde3f91910f01ee92ca2c91fcd0a0e))

# [3.246.0](https://github.com/tolgee/tolgee-platform/compare/v3.245.2...v3.246.0) (2026-11-19)


### Bug Fixes

* check Slack signatures against the raw request body ([#4068](https://github.com/tolgee/tolgee-platform/issues/4068)) ([40bf8a9](https://github.com/tolgee/tolgee-platform/commit/40bf8a90465d0b54d53c173bc888eaf7be893cb4)), closes [#4043](https://github.com/tolgee/tolgee-platform/issues/4043) [#4043](https://github.com/tolgee/tolgee-platform/issues/4043) [#4043](https://github.com/tolgee/tolgee-platform/issues/4043)


### Features

* allow API token access to AI prompt customization endpoints ([#4067](https://github.com/tolgee/tolgee-platform/issues/4067)) ([ea16ce3](https://github.com/tolgee/tolgee-platform/commit/ea16ce394449659c57f55f8c85e8c32cdda99756))

## [3.245.2](https://github.com/tolgee/tolgee-platform/compare/v3.245.1...v3.245.2) (2026-11-19)


### Bug Fixes

* find a newly created language when the cached language list is stale ([#4061](https://github.com/tolgee/tolgee-platform/issues/4061)) ([7a2c1c2](https://github.com/tolgee/tolgee-platform/commit/7a2c1c2f8bb65b37887d887e62234520ea8d42e1))

## [3.245.1](https://github.com/tolgee/tolgee-platform/compare/v3.245.0...v3.245.1) (2026-11-18)


### Bug Fixes

* disable the vulnerable Base64 intrinsic in the Docker image (CVE-2026-114938) ([#4063](https://github.com/tolgee/tolgee-platform/issues/4063)) ([4b66187](https://github.com/tolgee/tolgee-platform/commit/4b661874a5ad12bc40549071ce414a19912c3f36))

# [3.245.0](https://github.com/tolgee/tolgee-platform/compare/v3.244.0...v3.245.0) (2026-11-18)


### Features

* filter translations by AI review score ([#4060](https://github.com/tolgee/tolgee-platform/issues/4060)) ([9651419](https://github.com/tolgee/tolgee-platform/commit/9651419b90ececed80b1cb513cc2f3196a8f015e))

# [3.244.0](https://github.com/tolgee/tolgee-platform/compare/v3.243.2...v3.244.0) (2026-11-18)


### Bug Fixes

* bump OkHttp to 4.12.1 to block compromised eMudhra certificates ([#4059](https://github.com/tolgee/tolgee-platform/issues/4059)) ([11fbec8](https://github.com/tolgee/tolgee-platform/commit/11fbec80331bfef7ae1ad7104b20e06e2165795e)), closes [#4019](https://github.com/tolgee/tolgee-platform/issues/4019)
* verify the Slack signature for every interactivity payload ([#4043](https://github.com/tolgee/tolgee-platform/issues/4043)) ([bdd7d33](https://github.com/tolgee/tolgee-platform/commit/bdd7d330e031a0eb84d1cbeda3251695488353a5))


### Features

* community translation foundation (pitch tolgee/tolgee-platform[#3987](https://github.com/tolgee/tolgee-platform/issues/3987)) ([#3996](https://github.com/tolgee/tolgee-platform/issues/3996)) ([5212e6f](https://github.com/tolgee/tolgee-platform/commit/5212e6fd8c9a04c179ce14b1083456c2f9134f3d)), closes [tolgee/billing#350](https://github.com/tolgee/billing/issues/350) [tolgee/billing#350](https://github.com/tolgee/billing/issues/350)

## [3.243.2](https://github.com/tolgee/tolgee-platform/compare/v3.243.1...v3.243.2) (2026-11-17)


### Bug Fixes

* return to the page that required login after social and SSO login ([#4040](https://github.com/tolgee/tolgee-platform/issues/4040)) ([bc8f32b](https://github.com/tolgee/tolgee-platform/commit/bc8f32ba42aef6495da0525bdca1734e54a0aa17))

## [3.243.1](https://github.com/tolgee/tolgee-platform/compare/v3.243.0...v3.243.1) (2026-11-16)


### Performance Improvements

* faster branch creation ([#4047](https://github.com/tolgee/tolgee-platform/issues/4047)) ([d4fe402](https://github.com/tolgee/tolgee-platform/commit/d4fe402ad255302ce0713a24d72b711368171527)), closes [#4046](https://github.com/tolgee/tolgee-platform/issues/4046) [#4046](https://github.com/tolgee/tolgee-platform/issues/4046)

# [3.243.0](https://github.com/tolgee/tolgee-platform/compare/v3.242.8...v3.243.0) (2026-11-16)


### Bug Fixes

* delete users with a pending email verification ([#4057](https://github.com/tolgee/tolgee-platform/issues/4057)) ([fabaec0](https://github.com/tolgee/tolgee-platform/commit/fabaec0e55917bb929a8a846b72a065fe6656864))


### Features

* add AI review rules ([#4032](https://github.com/tolgee/tolgee-platform/issues/4032)) ([68383a0](https://github.com/tolgee/tolgee-platform/commit/68383a0d93caf2c1ccb09a1d719c00c33912ee2a)), closes [#3955](https://github.com/tolgee/tolgee-platform/issues/3955)

## [3.242.8](https://github.com/tolgee/tolgee-platform/compare/v3.242.7...v3.242.8) (2026-11-16)


### Bug Fixes

* own LLM provider keeps working when the organization is out of MT credits ([#4048](https://github.com/tolgee/tolgee-platform/issues/4048)) ([3bb9166](https://github.com/tolgee/tolgee-platform/commit/3bb9166041c731fa6107369038a84764024bc0b9))

## [3.242.7](https://github.com/tolgee/tolgee-platform/compare/v3.242.6...v3.242.7) (2026-11-12)


### Performance Improvements

* drop indexes that no query can use ([#4046](https://github.com/tolgee/tolgee-platform/issues/4046)) ([a67f725](https://github.com/tolgee/tolgee-platform/commit/a67f725eee307b7e7ed2d63c94566c4a84d34879))

## [3.242.6](https://github.com/tolgee/tolgee-platform/compare/v3.242.5...v3.242.6) (2026-11-11)


### Bug Fixes

* self-hosted AI translation of long texts times out too early ([#4045](https://github.com/tolgee/tolgee-platform/issues/4045)) ([d5fd514](https://github.com/tolgee/tolgee-platform/commit/d5fd5149267c70b5aeb54936c48975a75231576b)), closes [#4042](https://github.com/tolgee/tolgee-platform/issues/4042)

## [3.242.5](https://github.com/tolgee/tolgee-platform/compare/v3.242.4...v3.242.5) (2026-11-10)


### Performance Improvements

* merge preview loads keys and snapshots as plain rows instead of entities ([#4041](https://github.com/tolgee/tolgee-platform/issues/4041)) ([065b111](https://github.com/tolgee/tolgee-platform/commit/065b1119ed985866bd72ad283e06b56d193efd28))

## [3.242.4](https://github.com/tolgee/tolgee-platform/compare/v3.242.3...v3.242.4) (2026-11-06)


### Bug Fixes

* accept current passwords longer than 50 characters in account settings ([#4034](https://github.com/tolgee/tolgee-platform/issues/4034)) ([4845416](https://github.com/tolgee/tolgee-platform/commit/48454167968b89ecf426937da366cac2a51621cd)), closes [#4015](https://github.com/tolgee/tolgee-platform/issues/4015)

## [3.242.3](https://github.com/tolgee/tolgee-platform/compare/v3.242.2...v3.242.3) (2026-11-06)


### Bug Fixes

* update Tolgee SDK to 7.3.0 for in-context suggestions ([#4036](https://github.com/tolgee/tolgee-platform/issues/4036)) ([4c271b3](https://github.com/tolgee/tolgee-platform/commit/4c271b39acf38eed6f23d8fd586a6095a7013a73)), closes [tolgee/tolgee-js#3539](https://github.com/tolgee/tolgee-js/issues/3539) [#3780](https://github.com/tolgee/tolgee-platform/issues/3780)

## [3.242.2](https://github.com/tolgee/tolgee-platform/compare/v3.242.1...v3.242.2) (2026-11-05)


### Bug Fixes

* set projectId in the webapp Tolgee SDK config ([#4035](https://github.com/tolgee/tolgee-platform/issues/4035)) ([b47f6ce](https://github.com/tolgee/tolgee-platform/commit/b47f6cef56113ee92cca2b126d79957791a40ad0))

## [3.242.1](https://github.com/tolgee/tolgee-platform/compare/v3.242.0...v3.242.1) (2026-11-04)


### Bug Fixes

* Baidu machine translation drops lines and breaks HTML tags ([#4022](https://github.com/tolgee/tolgee-platform/issues/4022)) ([870181e](https://github.com/tolgee/tolgee-platform/commit/870181e6348c204146b42c332289e5d6686207ee))

# [3.242.0](https://github.com/tolgee/tolgee-platform/compare/v3.241.4...v3.242.0) (2026-11-03)


### Features

* prepare the MCP server for the Claude Connectors Directory ([#3977](https://github.com/tolgee/tolgee-platform/issues/3977)) ([799e21e](https://github.com/tolgee/tolgee-platform/commit/799e21e7288cee437d835404ea5646e85346b518))

## [3.241.4](https://github.com/tolgee/tolgee-platform/compare/v3.241.3...v3.241.4) (2026-11-02)


### Bug Fixes

* close the probe connection when waiting for autostarted Postgres ([#3982](https://github.com/tolgee/tolgee-platform/issues/3982)) ([c5b5867](https://github.com/tolgee/tolgee-platform/commit/c5b58675dea69dfcd6a1a62841c8560358cc81c3))

## [3.241.3](https://github.com/tolgee/tolgee-platform/compare/v3.241.2...v3.241.3) (2026-10-29)


### Bug Fixes

* bump Jackson and OpenTelemetry to patch Snyk-reported vulnerabilities ([#4018](https://github.com/tolgee/tolgee-platform/issues/4018)) ([1d80231](https://github.com/tolgee/tolgee-platform/commit/1d802310179b131c3883a4f0a318c307f9579fca))

## [3.241.2](https://github.com/tolgee/tolgee-platform/compare/v3.241.1...v3.241.2) (2026-10-29)


### Bug Fixes

* scope existing key metas in imports to the import's branch ([#4016](https://github.com/tolgee/tolgee-platform/issues/4016)) ([08f00cb](https://github.com/tolgee/tolgee-platform/commit/08f00cb19ca51c579912f05597d2ccb711b2ed35))

## [3.241.1](https://github.com/tolgee/tolgee-platform/compare/v3.241.0...v3.241.1) (2026-10-27)


### Bug Fixes

* don't reject requests with more than 10 Accept-Language locales ([#4010](https://github.com/tolgee/tolgee-platform/issues/4010)) ([4594a27](https://github.com/tolgee/tolgee-platform/commit/4594a277af785d56d2d9fd7c167e0fd614c93fc1)), closes [#4007](https://github.com/tolgee/tolgee-platform/issues/4007)

# [3.241.0](https://github.com/tolgee/tolgee-platform/compare/v3.240.3...v3.241.0) (2026-10-27)


### Features

* show hosted words on the project dashboard ([#4000](https://github.com/tolgee/tolgee-platform/issues/4000)) ([514c6e7](https://github.com/tolgee/tolgee-platform/commit/514c6e7f48b440764be8c8629c2887fcab777eac))

## [3.240.3](https://github.com/tolgee/tolgee-platform/compare/v3.240.2...v3.240.3) (2026-10-26)


### Bug Fixes

* send emails with the standard UTF-8 charset name ([#4008](https://github.com/tolgee/tolgee-platform/issues/4008)) ([d171a08](https://github.com/tolgee/tolgee-platform/commit/d171a080f267c71758aa006f0cfad6bef6da086e))

## [3.240.2](https://github.com/tolgee/tolgee-platform/compare/v3.240.1...v3.240.2) (2026-10-26)


### Bug Fixes

* bump Spring Boot to 4.1.2 and Hibernate to 7.4.10 for security fixes ([#4007](https://github.com/tolgee/tolgee-platform/issues/4007)) ([42a952d](https://github.com/tolgee/tolgee-platform/commit/42a952d205ea6675c574b80894acc87186db4add))

## [3.240.1](https://github.com/tolgee/tolgee-platform/compare/v3.240.0...v3.240.1) (2026-10-26)


### Performance Improvements

* speed up branch creation ([#4004](https://github.com/tolgee/tolgee-platform/issues/4004)) ([8a2ee62](https://github.com/tolgee/tolgee-platform/commit/8a2ee6290acf96e31001dde2d8ee826d058f861b))

# [3.240.0](https://github.com/tolgee/tolgee-platform/compare/v3.239.2...v3.240.0) (2026-10-26)


### Bug Fixes

* keep the key character limit when creating a branch ([#4006](https://github.com/tolgee/tolgee-platform/issues/4006)) ([0615ba4](https://github.com/tolgee/tolgee-platform/commit/0615ba454d52c11e858e56a905bad906cc34d72a))


### Features

* carry a one-time upgrade proration in the usage estimate ([#3985](https://github.com/tolgee/tolgee-platform/issues/3985)) ([db37032](https://github.com/tolgee/tolgee-platform/commit/db37032c32cd52c78948cb473574ca4e2b50cc01))

## [3.239.2](https://github.com/tolgee/tolgee-platform/compare/v3.239.1...v3.239.2) (2026-10-25)


### Bug Fixes

* list each translation once in the Slack new key message ([#3949](https://github.com/tolgee/tolgee-platform/issues/3949)) ([ce078f0](https://github.com/tolgee/tolgee-platform/commit/ce078f0fbb87a17a9d3e3f8970dff6c2134edddc)), closes [#3946](https://github.com/tolgee/tolgee-platform/issues/3946)
* parse multiple options and any language tag in Slack slash commands ([#3950](https://github.com/tolgee/tolgee-platform/issues/3950)) ([3f36120](https://github.com/tolgee/tolgee-platform/commit/3f361208b8aca11efefca0e19f105716dc433775)), closes [#3947](https://github.com/tolgee/tolgee-platform/issues/3947)

## [3.239.1](https://github.com/tolgee/tolgee-platform/compare/v3.239.0...v3.239.1) (2026-10-24)


### Bug Fixes

* remove vulnerable eMudhra root certificates from the Java trust store ([#4003](https://github.com/tolgee/tolgee-platform/issues/4003)) ([4e8e34d](https://github.com/tolgee/tolgee-platform/commit/4e8e34d67e4bd6aa57743f655ad1ca3d29ebf669))

# [3.239.0](https://github.com/tolgee/tolgee-platform/compare/v3.238.1...v3.239.0) (2026-10-23)


### Features

* add Community Translation announcement banner ([#3993](https://github.com/tolgee/tolgee-platform/issues/3993)) ([347cc5c](https://github.com/tolgee/tolgee-platform/commit/347cc5cdd81a9fe3b4ab290b10971f9c9f043629))
* add project switcher dropdown to the project breadcrumb ([#3873](https://github.com/tolgee/tolgee-platform/issues/3873)) ([b4b0f9d](https://github.com/tolgee/tolgee-platform/commit/b4b0f9d021744cfb2fab7831b3d3b6076a552ae6)), closes [#2150](https://github.com/tolgee/tolgee-platform/issues/2150) [#2737](https://github.com/tolgee/tolgee-platform/issues/2737) [/github.com/tolgee/tolgee-platform/issues/2737#issuecomment-2511611777](https://github.com//github.com/tolgee/tolgee-platform/issues/2737/issues/issuecomment-2511611777) [#2737](https://github.com/tolgee/tolgee-platform/issues/2737)

## [3.238.1](https://github.com/tolgee/tolgee-platform/compare/v3.238.0...v3.238.1) (2026-10-22)


### Bug Fixes

* bill plural machine translation correctly ([#3978](https://github.com/tolgee/tolgee-platform/issues/3978)) ([0bdb05c](https://github.com/tolgee/tolgee-platform/commit/0bdb05c3aa8206f8ded4d0f6396149905a17f2c4)), closes [#2145](https://github.com/tolgee/tolgee-platform/issues/2145)
* duplicated rows in import translations preview ([#3994](https://github.com/tolgee/tolgee-platform/issues/3994)) ([96d5112](https://github.com/tolgee/tolgee-platform/commit/96d51124c96c0757d0e259640b9f2331793b9a1d))

# [3.238.0](https://github.com/tolgee/tolgee-platform/compare/v3.237.2...v3.238.0) (2026-10-22)


### Features

* revert "per-organization plan feature grants and hidden features ([#3990](https://github.com/tolgee/tolgee-platform/issues/3990))" ([#3995](https://github.com/tolgee/tolgee-platform/issues/3995)) ([562ebe0](https://github.com/tolgee/tolgee-platform/commit/562ebe0b639f2725ecd44129b388eaa905addc42)), closes [tolgee/billing#339](https://github.com/tolgee/billing/issues/339)

## [3.237.2](https://github.com/tolgee/tolgee-platform/compare/v3.237.1...v3.237.2) (2026-10-21)


### Performance Improvements

* count usage words and keys without grouping projects that cannot repeat a key name ([#3989](https://github.com/tolgee/tolgee-platform/issues/3989)) ([2713112](https://github.com/tolgee/tolgee-platform/commit/2713112e5fc6e6d673d631278041e2dca93411b7))

## [3.237.1](https://github.com/tolgee/tolgee-platform/compare/v3.237.0...v3.237.1) (2026-10-20)


### Bug Fixes

* Snyk findings — upgrade jjwt to 0.12.6, document gosu false positives ([#3991](https://github.com/tolgee/tolgee-platform/issues/3991)) ([64a192d](https://github.com/tolgee/tolgee-platform/commit/64a192d2b4414c57bc18782a5d69576eb880de02))

# [3.237.0](https://github.com/tolgee/tolgee-platform/compare/v3.236.1...v3.237.0) (2026-10-19)


### Features

* per-organization plan feature grants and hidden features ([#3990](https://github.com/tolgee/tolgee-platform/issues/3990)) ([abbe8ee](https://github.com/tolgee/tolgee-platform/commit/abbe8ee7c460e7230a1b120af745d7fd5220e984)), closes [#3984](https://github.com/tolgee/tolgee-platform/issues/3984) [#3981](https://github.com/tolgee/tolgee-platform/issues/3981) [tolgee/billing#336](https://github.com/tolgee/billing/issues/336)

## [3.236.1](https://github.com/tolgee/tolgee-platform/compare/v3.236.0...v3.236.1) (2026-10-16)


### Bug Fixes

* stop batch operation dialog hanging on "Finalizing…" ([#3959](https://github.com/tolgee/tolgee-platform/issues/3959)) ([ae52e5c](https://github.com/tolgee/tolgee-platform/commit/ae52e5c21f5b63fa8911fde3d35d6fa799811ce4)), closes [#3948](https://github.com/tolgee/tolgee-platform/issues/3948) [#3892](https://github.com/tolgee/tolgee-platform/issues/3892)

# [3.236.0](https://github.com/tolgee/tolgee-platform/compare/v3.235.0...v3.236.0) (2026-10-15)


### Features

* add an error for picking a plan tier below the organization's word count ([#3968](https://github.com/tolgee/tolgee-platform/issues/3968)) ([f5f2948](https://github.com/tolgee/tolgee-platform/commit/f5f294880bbd01cabac9c8ad7dde186f043aceb0))

# [3.235.0](https://github.com/tolgee/tolgee-platform/compare/v3.234.2...v3.235.0) (2026-10-15)


### Features

* add language-scoped filter for translations never included in a task ([#3871](https://github.com/tolgee/tolgee-platform/issues/3871)) ([abfab54](https://github.com/tolgee/tolgee-platform/commit/abfab5441451fc9f9f052728cffb40a513e64272)), closes [#3848](https://github.com/tolgee/tolgee-platform/issues/3848) [tolgee/billing#299](https://github.com/tolgee/billing/issues/299)

## [3.234.2](https://github.com/tolgee/tolgee-platform/compare/v3.234.1...v3.234.2) (2026-10-14)


### Performance Improvements

* index exact-text translation memory lookups ([#3974](https://github.com/tolgee/tolgee-platform/issues/3974)) ([14f08c7](https://github.com/tolgee/tolgee-platform/commit/14f08c7bbb9b3992cbd5839a0384018c09504ba2))

## [3.234.1](https://github.com/tolgee/tolgee-platform/compare/v3.234.0...v3.234.1) (2026-10-14)


### Bug Fixes

* stop the log flood from batch translation jobs that hit a plan or credit limit ([#3969](https://github.com/tolgee/tolgee-platform/issues/3969)) ([fed205a](https://github.com/tolgee/tolgee-platform/commit/fed205ad23004b826ab7a544ee35c446a2205553)), closes [#3642](https://github.com/tolgee/tolgee-platform/issues/3642)

# [3.234.0](https://github.com/tolgee/tolgee-platform/compare/v3.233.0...v3.234.0) (2026-10-13)


### Features

* platform support for the post-signup onboarding survey ([#3909](https://github.com/tolgee/tolgee-platform/issues/3909)) ([04cafed](https://github.com/tolgee/tolgee-platform/commit/04cafed778130966180918c39a4c2a6fe6f83c80)), closes [tolgee/billing#314](https://github.com/tolgee/billing/issues/314)

# [3.233.0](https://github.com/tolgee/tolgee-platform/compare/v3.232.0...v3.233.0) (2026-10-13)


### Features

* export page redesign with tag filters and remembered export setup ([#3973](https://github.com/tolgee/tolgee-platform/issues/3973)) ([90188bc](https://github.com/tolgee/tolgee-platform/commit/90188bcd1806780f7c9c0c3a19bf123a27cbc8ac))

# [3.232.0](https://github.com/tolgee/tolgee-platform/compare/v3.231.0...v3.232.0) (2026-10-13)


### Features

* show a top banner when the subscription payment failed ([#3967](https://github.com/tolgee/tolgee-platform/issues/3967)) ([66520a8](https://github.com/tolgee/tolgee-platform/commit/66520a8b01ddef36978bda4a710912932a140185))

# [3.231.0](https://github.com/tolgee/tolgee-platform/compare/v3.230.0...v3.231.0) (2026-10-13)


### Features

* add filter by key pluralization to translations view ([#3972](https://github.com/tolgee/tolgee-platform/issues/3972)) ([1ca5b49](https://github.com/tolgee/tolgee-platform/commit/1ca5b493853ae2c9fa7d2cdfadf00f89eed86d23))

# [3.230.0](https://github.com/tolgee/tolgee-platform/compare/v3.229.0...v3.230.0) (2026-10-09)


### Features

* OAuth 2.1 for MCP clients — audience binding, client ID metadata documents and SSRF hardening ([#3944](https://github.com/tolgee/tolgee-platform/issues/3944)) ([bd3d71e](https://github.com/tolgee/tolgee-platform/commit/bd3d71e98d2c1e77d737fac501d36bab65f9a30f)), closes [tolgee/tolgee-platform#3907](https://github.com/tolgee/tolgee-platform/issues/3907) [tolgee/tolgee-cli#210](https://github.com/tolgee/tolgee-cli/issues/210)

# [3.229.0](https://github.com/tolgee/tolgee-platform/compare/v3.228.0...v3.229.0) (2026-10-09)


### Features

* allow uploading content delivery files as public-read to S3 storages ([#3962](https://github.com/tolgee/tolgee-platform/issues/3962)) ([ec2c285](https://github.com/tolgee/tolgee-platform/commit/ec2c285e40d44cee86fb775b5be5cbac1a5276df))

# [3.228.0](https://github.com/tolgee/tolgee-platform/compare/v3.227.0...v3.228.0) (2026-10-09)


### Features

* ask self-hosted admins for a G2 review on startup ([#3971](https://github.com/tolgee/tolgee-platform/issues/3971)) ([3772e92](https://github.com/tolgee/tolgee-platform/commit/3772e92bf74b85d55a9acd38d392852dfb9fc4ad))

# [3.227.0](https://github.com/tolgee/tolgee-platform/compare/v3.226.3...v3.227.0) (2026-10-09)


### Features

* suggestions in the in-context dialog for community members (pitch tolgee/tolgee-platform[#3780](https://github.com/tolgee/tolgee-platform/issues/3780)) ([#3930](https://github.com/tolgee/tolgee-platform/issues/3930)) ([1e04181](https://github.com/tolgee/tolgee-platform/commit/1e04181f7e475c393216fd02d0344f2d28b76ad9)), closes [tolgee/tolgee-platform#3937](https://github.com/tolgee/tolgee-platform/issues/3937) [tolgee/tolgee-js#3539](https://github.com/tolgee/tolgee-js/issues/3539) [tolgee/chrome-plugin#44](https://github.com/tolgee/chrome-plugin/issues/44) [tolgee/documentation#1144](https://github.com/tolgee/documentation/issues/1144)

## [3.226.3](https://github.com/tolgee/tolgee-platform/compare/v3.226.2...v3.226.3) (2026-10-07)


### Bug Fixes

* reject requests on rate limit bucket contention instead of queueing threads ([#3908](https://github.com/tolgee/tolgee-platform/issues/3908)) ([391d5c2](https://github.com/tolgee/tolgee-platform/commit/391d5c258b1906d21b62e83e17b40428870b6f65))

## [3.226.2](https://github.com/tolgee/tolgee-platform/compare/v3.226.1...v3.226.2) (2026-10-06)


### Bug Fixes

* reject deleted languages when setting permissions ([#3958](https://github.com/tolgee/tolgee-platform/issues/3958)) ([c00200f](https://github.com/tolgee/tolgee-platform/commit/c00200f727d14cff0dc1b7938c1896dfdf4f788f)), closes [#3765](https://github.com/tolgee/tolgee-platform/issues/3765)

## [3.226.1](https://github.com/tolgee/tolgee-platform/compare/v3.226.0...v3.226.1) (2026-10-06)


### Bug Fixes

* config properties that fail startup when set ([#3965](https://github.com/tolgee/tolgee-platform/issues/3965)) ([4fd4046](https://github.com/tolgee/tolgee-platform/commit/4fd4046d40b1579c91065856fdf103abe11f8c4f))

# [3.226.0](https://github.com/tolgee/tolgee-platform/compare/v3.225.0...v3.226.0) (2026-10-05)


### Features

* show a top banner when the organization reaches its plan limit ([#3898](https://github.com/tolgee/tolgee-platform/issues/3898)) ([ce04342](https://github.com/tolgee/tolgee-platform/commit/ce04342dd2cfb6c969a8cb68c9828b20a98336f1)), closes [#3142](https://github.com/tolgee/tolgee-platform/issues/3142) [tolgee/billing#310](https://github.com/tolgee/billing/issues/310)

# [3.225.0](https://github.com/tolgee/tolgee-platform/compare/v3.224.11...v3.225.0) (2026-10-05)


### Bug Fixes

* upgrade embedded Tomcat to 11.0.26 ([#3960](https://github.com/tolgee/tolgee-platform/issues/3960)) ([877ff57](https://github.com/tolgee/tolgee-platform/commit/877ff5746dd3d7f2f09d827bc226aaa36a7361be))


### Features

* add Figma plugin new version announcement banner ([#3963](https://github.com/tolgee/tolgee-platform/issues/3963)) ([95b0f1c](https://github.com/tolgee/tolgee-platform/commit/95b0f1c6c2e3bb53a4ff7abfcd0bace077871afb))

## [3.224.11](https://github.com/tolgee/tolgee-platform/compare/v3.224.10...v3.224.11) (2026-10-01)


### Bug Fixes

* stop dropping characters typed into the key name and JSON editors ([#3948](https://github.com/tolgee/tolgee-platform/issues/3948)) ([15aa9d5](https://github.com/tolgee/tolgee-platform/commit/15aa9d544210cc5cedc213eeec882be213e1657d)), closes [#3892](https://github.com/tolgee/tolgee-platform/issues/3892)

## [3.224.10](https://github.com/tolgee/tolgee-platform/compare/v3.224.9...v3.224.10) (2026-09-30)


### Bug Fixes

* bump netty to 4.2.18 to patch Snyk-reported vulnerabilities ([#3954](https://github.com/tolgee/tolgee-platform/issues/3954)) ([db26f1e](https://github.com/tolgee/tolgee-platform/commit/db26f1ee6a9697072ee3f3a2fa4287e31aaa4fb7))

## [3.224.9](https://github.com/tolgee/tolgee-platform/compare/v3.224.8...v3.224.9) (2026-09-28)


### Bug Fixes

* deterministic tiebreak for equal translation memory matches ([#3920](https://github.com/tolgee/tolgee-platform/issues/3920)) ([8c6e11d](https://github.com/tolgee/tolgee-platform/commit/8c6e11d68345b83d5a7d514ab1ed646f8002ce7e)), closes [#3913](https://github.com/tolgee/tolgee-platform/issues/3913)

## [3.224.8](https://github.com/tolgee/tolgee-platform/compare/v3.224.7...v3.224.8) (2026-09-25)


### Bug Fixes

* Slack notifications — gate big-operation summary and count keys not translations ([#3945](https://github.com/tolgee/tolgee-platform/issues/3945)) ([e90c485](https://github.com/tolgee/tolgee-platform/commit/e90c4857b45063bdc8b5994e0a64e909ff30e2d8))

## [3.224.7](https://github.com/tolgee/tolgee-platform/compare/v3.224.6...v3.224.7) (2026-09-24)


### Bug Fixes

* deliver the STOMP ERROR frame before closing the websocket ([#3940](https://github.com/tolgee/tolgee-platform/issues/3940)) ([0f6863c](https://github.com/tolgee/tolgee-platform/commit/0f6863c2ea6319c4aab04a60603920e509314b19)), closes [tolgee/billing#321](https://github.com/tolgee/billing/issues/321) [#3900](https://github.com/tolgee/tolgee-platform/issues/3900) [#3900](https://github.com/tolgee/tolgee-platform/issues/3900) [tolgee/billing#321](https://github.com/tolgee/billing/issues/321) [spring-projects/spring-framework#37328](https://github.com/spring-projects/spring-framework/issues/37328)

## [3.224.6](https://github.com/tolgee/tolgee-platform/compare/v3.224.5...v3.224.6) (2026-09-22)


### Bug Fixes

* call React hooks unconditionally (React error [#310](https://github.com/tolgee/tolgee-platform/issues/310) on opening a public project) ([#3929](https://github.com/tolgee/tolgee-platform/issues/3929)) ([3f4e207](https://github.com/tolgee/tolgee-platform/commit/3f4e207d835bca1867eb167ed9ebc8c1c05a3554)), closes [tolgee/billing#319](https://github.com/tolgee/billing/issues/319)
* redirect users without an organization to community projects instead of spinning forever ([#3922](https://github.com/tolgee/tolgee-platform/issues/3922)) ([474d82b](https://github.com/tolgee/tolgee-platform/commit/474d82b6ca8a7b62fcd4e1f0af5da5226ad8b909)), closes [#3883](https://github.com/tolgee/tolgee-platform/issues/3883) [#3816](https://github.com/tolgee/tolgee-platform/issues/3816)
* sign-up fails when the auto-created organization name exceeds 50 characters ([#3925](https://github.com/tolgee/tolgee-platform/issues/3925)) ([0c4c463](https://github.com/tolgee/tolgee-platform/commit/0c4c463fee8cd472fdd40d3bcc6067508f6cfd89)), closes [#3816](https://github.com/tolgee/tolgee-platform/issues/3816) [#3816](https://github.com/tolgee/tolgee-platform/issues/3816)
* stop reporting business events from public-project viewers as errors ([#3927](https://github.com/tolgee/tolgee-platform/issues/3927)) ([b96f474](https://github.com/tolgee/tolgee-platform/commit/b96f47487d8ed5ac3e4e6c87703c1f0b1c5df3b8)), closes [#3883](https://github.com/tolgee/tolgee-platform/issues/3883) [#3816](https://github.com/tolgee/tolgee-platform/issues/3816)

## [3.224.5](https://github.com/tolgee/tolgee-platform/compare/v3.224.4...v3.224.5) (2026-09-21)


### Bug Fixes

* release Redisson locks when the holding thread is interrupted ([#3932](https://github.com/tolgee/tolgee-platform/issues/3932)) ([922feb6](https://github.com/tolgee/tolgee-platform/commit/922feb6461a84e21e98348c2896b6eb282e13c87)), closes [#3899](https://github.com/tolgee/tolgee-platform/issues/3899) [#3899](https://github.com/tolgee/tolgee-platform/issues/3899)

## [3.224.4](https://github.com/tolgee/tolgee-platform/compare/v3.224.3...v3.224.4) (2026-09-21)


### Bug Fixes

* bump Spring Cloud Azure to 7.4.0 to patch CVE-2026-69854 ([#3933](https://github.com/tolgee/tolgee-platform/issues/3933)) ([6f9086c](https://github.com/tolgee/tolgee-platform/commit/6f9086c16663d9e262c3274adfda505df2379703))

## [3.224.3](https://github.com/tolgee/tolgee-platform/compare/v3.224.2...v3.224.3) (2026-09-21)


### Bug Fixes

* build the project dashboard billing link from the organization slug ([#3921](https://github.com/tolgee/tolgee-platform/issues/3921)) ([d6f55ee](https://github.com/tolgee/tolgee-platform/commit/d6f55ee2195ea0d7026ac68f23fc9c4955bb315c)), closes [#3816](https://github.com/tolgee/tolgee-platform/issues/3816)

## [3.224.2](https://github.com/tolgee/tolgee-platform/compare/v3.224.1...v3.224.2) (2026-09-17)


### Bug Fixes

* audit existing exception handling done by matching error message ([#3829](https://github.com/tolgee/tolgee-platform/issues/3829)) ([551a2a1](https://github.com/tolgee/tolgee-platform/commit/551a2a14f60b5ea7af28a06cb749fe1d8f341705)), closes [tolgee/billing#285](https://github.com/tolgee/billing/issues/285) [tolgee/billing#285](https://github.com/tolgee/billing/issues/285)

## [3.224.1](https://github.com/tolgee/tolgee-platform/compare/v3.224.0...v3.224.1) (2026-09-17)


### Bug Fixes

* let users without an organization open public projects ([#3883](https://github.com/tolgee/tolgee-platform/issues/3883)) ([ed3dcac](https://github.com/tolgee/tolgee-platform/commit/ed3dcaca86c2d2e7ab2c6d9f8b50f67a80702d32)), closes [#3816](https://github.com/tolgee/tolgee-platform/issues/3816) [#3816](https://github.com/tolgee/tolgee-platform/issues/3816)

# [3.224.0](https://github.com/tolgee/tolgee-platform/compare/v3.223.1...v3.224.0) (2026-09-16)


### Features

* allow organization owners to disable and re-enable managed users (SSO users) ([#3759](https://github.com/tolgee/tolgee-platform/issues/3759)) ([87a69f1](https://github.com/tolgee/tolgee-platform/commit/87a69f153d7108d1e14689f68b6796a81097f54d)), closes [#3275](https://github.com/tolgee/tolgee-platform/issues/3275) [tolgee/billing#305](https://github.com/tolgee/billing/issues/305) [tolgee/billing#305](https://github.com/tolgee/billing/issues/305)

## [3.223.1](https://github.com/tolgee/tolgee-platform/compare/v3.223.0...v3.223.1) (2026-09-16)


### Bug Fixes

* mirror import fails on soft-deleted imports' import_language rows ([#3916](https://github.com/tolgee/tolgee-platform/issues/3916)) ([3517faf](https://github.com/tolgee/tolgee-platform/commit/3517faf00f76cd752e0fe3aa9f96ab94e28656c6)), closes [#3804](https://github.com/tolgee/tolgee-platform/issues/3804) [#3853](https://github.com/tolgee/tolgee-platform/issues/3853)

# [3.223.0](https://github.com/tolgee/tolgee-platform/compare/v3.222.1...v3.223.0) (2026-09-16)


### Features

* word-based pricing ([#3831](https://github.com/tolgee/tolgee-platform/issues/3831)) ([c753d9f](https://github.com/tolgee/tolgee-platform/commit/c753d9f58c375882304a29bf7d8e496734a069e1))

## [3.222.1](https://github.com/tolgee/tolgee-platform/compare/v3.222.0...v3.222.1) (2026-09-16)


### Bug Fixes

* close websocket authentication holes and authenticate OAuth2 tokens on the socket ([#3900](https://github.com/tolgee/tolgee-platform/issues/3900)) ([200572d](https://github.com/tolgee/tolgee-platform/commit/200572df795c80d591cf1af5bf493c0e5a56a5a6)), closes [#3893](https://github.com/tolgee/tolgee-platform/issues/3893)

# [3.222.0](https://github.com/tolgee/tolgee-platform/compare/v3.221.3...v3.222.0) (2026-09-15)


### Features

* exact match in scoped search (key:=name) ([#3915](https://github.com/tolgee/tolgee-platform/issues/3915)) ([614b1b4](https://github.com/tolgee/tolgee-platform/commit/614b1b4eb7acdfcbc9ba2c339f035d1e744bd072)), closes [#3914](https://github.com/tolgee/tolgee-platform/issues/3914)

## [3.221.3](https://github.com/tolgee/tolgee-platform/compare/v3.221.2...v3.221.3) (2026-09-15)


### Bug Fixes

* bump MCP Java SDK to 2.0.1 to accept newer client capabilities ([#3918](https://github.com/tolgee/tolgee-platform/issues/3918)) ([4efbc0f](https://github.com/tolgee/tolgee-platform/commit/4efbc0f796064ed8151e60958f5bb3303611402f))

## [3.221.2](https://github.com/tolgee/tolgee-platform/compare/v3.221.1...v3.221.2) (2026-09-08)


### Bug Fixes

* show the plan limit popover to members without an organization role ([#3903](https://github.com/tolgee/tolgee-platform/issues/3903)) ([df1fe21](https://github.com/tolgee/tolgee-platform/commit/df1fe21f35e920e0276d8ead33f3291c132bac20))

## [3.221.1](https://github.com/tolgee/tolgee-platform/compare/v3.221.0...v3.221.1) (2026-09-08)


### Bug Fixes

* stop dropping characters typed into the AI prompt editor ([#3892](https://github.com/tolgee/tolgee-platform/issues/3892)) ([c88fc7f](https://github.com/tolgee/tolgee-platform/commit/c88fc7f107e32c56967b3da05e0c2a0260ae0b70))
* wrap long unbreakable comment text so the resolve action stays reachable ([#3906](https://github.com/tolgee/tolgee-platform/issues/3906)) ([87e178d](https://github.com/tolgee/tolgee-platform/commit/87e178d243e2afb0cd31c03c307390d801950708)), closes [#3905](https://github.com/tolgee/tolgee-platform/issues/3905)

# [3.221.0](https://github.com/tolgee/tolgee-platform/compare/v3.220.0...v3.221.0) (2026-09-07)


### Features

* support Azure Blob Storage as main file storage ([91534b2](https://github.com/tolgee/tolgee-platform/commit/91534b2ad1d78101ba80872883d9d4ccbb50c147))

# [3.220.0](https://github.com/tolgee/tolgee-platform/compare/v3.219.7...v3.220.0) (2026-09-05)


### Features

* OAuth 2.1 authorization server ([#3893](https://github.com/tolgee/tolgee-platform/issues/3893)) ([6ef6a0f](https://github.com/tolgee/tolgee-platform/commit/6ef6a0f931a69987dce563ceba329032dc3006f5)), closes [#3849](https://github.com/tolgee/tolgee-platform/issues/3849) [#3879](https://github.com/tolgee/tolgee-platform/issues/3879) [#3880](https://github.com/tolgee/tolgee-platform/issues/3880) [#3885](https://github.com/tolgee/tolgee-platform/issues/3885) [#3826](https://github.com/tolgee/tolgee-platform/issues/3826) [tolgee/billing#311](https://github.com/tolgee/billing/issues/311)

## [3.219.7](https://github.com/tolgee/tolgee-platform/compare/v3.219.6...v3.219.7) (2026-09-02)


### Bug Fixes

* bump Jackson to 2.21.6 / 3.1.6 to patch CVE-2026-19032 ([#3895](https://github.com/tolgee/tolgee-platform/issues/3895)) ([2ec5372](https://github.com/tolgee/tolgee-platform/commit/2ec537287bd270bf71f15b29d0c3a9bc7f386a8f)), closes [#3866](https://github.com/tolgee/tolgee-platform/issues/3866) [#3840](https://github.com/tolgee/tolgee-platform/issues/3840) [#3857](https://github.com/tolgee/tolgee-platform/issues/3857) [#6115](https://github.com/tolgee/tolgee-platform/issues/6115) [#6156](https://github.com/tolgee/tolgee-platform/issues/6156) [#6101](https://github.com/tolgee/tolgee-platform/issues/6101) [#6133](https://github.com/tolgee/tolgee-platform/issues/6133) [#6165](https://github.com/tolgee/tolgee-platform/issues/6165)

## [3.219.6](https://github.com/tolgee/tolgee-platform/compare/v3.219.5...v3.219.6) (2026-09-02)


### Bug Fixes

* hard-delete project fails on branch merge, snapshot and content delivery FKs ([#3853](https://github.com/tolgee/tolgee-platform/issues/3853)) ([857b8e7](https://github.com/tolgee/tolgee-platform/commit/857b8e70da997d181bc8409fc1394498b9bf4943)), closes [#3832](https://github.com/tolgee/tolgee-platform/issues/3832) [#3832](https://github.com/tolgee/tolgee-platform/issues/3832) [#3804](https://github.com/tolgee/tolgee-platform/issues/3804) [#3832](https://github.com/tolgee/tolgee-platform/issues/3832)

## [3.219.5](https://github.com/tolgee/tolgee-platform/compare/v3.219.4...v3.219.5) (2026-09-01)


### Bug Fixes

* size the async and streaming thread pools instead of leaving both single-threaded ([#3843](https://github.com/tolgee/tolgee-platform/issues/3843)) ([cf3cb3c](https://github.com/tolgee/tolgee-platform/commit/cf3cb3cd0af09b3e9152e13b7993642cb945424a)), closes [tolgee/deployment#801](https://github.com/tolgee/deployment/issues/801) [tolgee/deployment#801](https://github.com/tolgee/deployment/issues/801) [tolgee/billing#291](https://github.com/tolgee/billing/issues/291)

## [3.219.4](https://github.com/tolgee/tolgee-platform/compare/v3.219.3...v3.219.4) (2026-08-31)


### Bug Fixes

* keep re-launched batch chunks cancellable ([#3881](https://github.com/tolgee/tolgee-platform/issues/3881)) ([5c48854](https://github.com/tolgee/tolgee-platform/commit/5c48854b6d31a6ffab7db4576c858a70519d89dc))

## [3.219.3](https://github.com/tolgee/tolgee-platform/compare/v3.219.2...v3.219.3) (2026-08-28)


### Bug Fixes

* bump vulnerable dependencies flagged by Snyk ([#3877](https://github.com/tolgee/tolgee-platform/issues/3877)) ([a502bd5](https://github.com/tolgee/tolgee-platform/commit/a502bd568634b962f95cfd01b7ee319734cda53c))

## [3.219.2](https://github.com/tolgee/tolgee-platform/compare/v3.219.1...v3.219.2) (2026-08-27)


### Bug Fixes

* bump Spring Boot to 4.1.1 to patch Snyk-reported vulnerabilities ([#3876](https://github.com/tolgee/tolgee-platform/issues/3876)) ([3abfbb5](https://github.com/tolgee/tolgee-platform/commit/3abfbb58b1a4892bc11c5edcf0002df28e432e81)), closes [#3804](https://github.com/tolgee/tolgee-platform/issues/3804) [#3866](https://github.com/tolgee/tolgee-platform/issues/3866)

## [3.219.1](https://github.com/tolgee/tolgee-platform/compare/v3.219.0...v3.219.1) (2026-08-26)


### Bug Fixes

* Text overflow in keys Search field/[#3852](https://github.com/tolgee/tolgee-platform/issues/3852) ([#3875](https://github.com/tolgee/tolgee-platform/issues/3875)) ([44fa434](https://github.com/tolgee/tolgee-platform/commit/44fa43436469d4c12ea0cf0daede769fb1262c50))

# [3.219.0](https://github.com/tolgee/tolgee-platform/compare/v3.218.6...v3.219.0) (2026-08-26)


### Features

* show non-breaking and zero-width characters in the web UI ([#3850](https://github.com/tolgee/tolgee-platform/issues/3850)) ([6f2f89b](https://github.com/tolgee/tolgee-platform/commit/6f2f89b062e9d95567345af75d4501edef7dd9a4)), closes [#3041](https://github.com/tolgee/tolgee-platform/issues/3041)

## [3.218.6](https://github.com/tolgee/tolgee-platform/compare/v3.218.5...v3.218.6) (2026-08-22)


### Bug Fixes

* bump netty to 4.2.17 via Spring dependency-management property ([#3866](https://github.com/tolgee/tolgee-platform/issues/3866)) ([0e7563f](https://github.com/tolgee/tolgee-platform/commit/0e7563fbd8e90c86a6043c6de9ed56892cdb1d18)), closes [#3865](https://github.com/tolgee/tolgee-platform/issues/3865)

## [3.218.5](https://github.com/tolgee/tolgee-platform/compare/v3.218.4...v3.218.5) (2026-08-22)


### Bug Fixes

* drop httpclient5 5.4.4 pin, use Spring Boot managed version ([#3865](https://github.com/tolgee/tolgee-platform/issues/3865)) ([fcee7a3](https://github.com/tolgee/tolgee-platform/commit/fcee7a3877d78e39c5a1a3f599b9a091244b9073))

## [3.218.4](https://github.com/tolgee/tolgee-platform/compare/v3.218.3...v3.218.4) (2026-08-21)


### Bug Fixes

* add tooltip and responsive wrapping for long language names ([#3611](https://github.com/tolgee/tolgee-platform/issues/3611)) ([#3657](https://github.com/tolgee/tolgee-platform/issues/3657)) ([4d3755c](https://github.com/tolgee/tolgee-platform/commit/4d3755c1cec65211d9108b7e5a6871dc9f1da887))

## [3.218.3](https://github.com/tolgee/tolgee-platform/compare/v3.218.2...v3.218.3) (2026-08-18)


### Bug Fixes

* Revert "fix: set correct MIME type on content delivery published files ([#3836](https://github.com/tolgee/tolgee-platform/issues/3836))" ([eca6fbe](https://github.com/tolgee/tolgee-platform/commit/eca6fbe0ae83d8f20b1553a024fd28e238db3c25))

## [3.218.2](https://github.com/tolgee/tolgee-platform/compare/v3.218.1...v3.218.2) (2026-08-18)


### Bug Fixes

* restore Jackson 2 handling of absent numeric fields ([#3857](https://github.com/tolgee/tolgee-platform/issues/3857)) ([510ca06](https://github.com/tolgee/tolgee-platform/commit/510ca06d8c81a0a06eb14fdb0f20d803ece56eaa)), closes [#3804](https://github.com/tolgee/tolgee-platform/issues/3804) [#3856](https://github.com/tolgee/tolgee-platform/issues/3856)

## [3.218.1](https://github.com/tolgee/tolgee-platform/compare/v3.218.0...v3.218.1) (2026-08-17)


### Bug Fixes

* set correct MIME type on content delivery published files ([#3836](https://github.com/tolgee/tolgee-platform/issues/3836)) ([299dc9d](https://github.com/tolgee/tolgee-platform/commit/299dc9d1d9f3e15ed7ae336826edafc098f56cc9)), closes [#2504](https://github.com/tolgee/tolgee-platform/issues/2504)

# [3.218.0](https://github.com/tolgee/tolgee-platform/compare/v3.217.0...v3.218.0) (2026-08-06)


### Features

* add character counter to AI and project description fields ([#3847](https://github.com/tolgee/tolgee-platform/issues/3847)) ([70957ca](https://github.com/tolgee/tolgee-platform/commit/70957ca3baae9268830b81be3c111404fe69f89d)), closes [#3833](https://github.com/tolgee/tolgee-platform/issues/3833)

# [3.217.0](https://github.com/tolgee/tolgee-platform/compare/v3.216.4...v3.217.0) (2026-08-06)


### Features

* server default LLM model selectable as "default" in prompts ([#3838](https://github.com/tolgee/tolgee-platform/issues/3838)) ([a434007](https://github.com/tolgee/tolgee-platform/commit/a4340079d8bf61354e43bd6ae4e8165034e0f641))

## [3.216.4](https://github.com/tolgee/tolgee-platform/compare/v3.216.3...v3.216.4) (2026-08-05)


### Performance Improvements

* reduce Redis round-trips in pub/sub and batch-job state ([#3822](https://github.com/tolgee/tolgee-platform/issues/3822)) ([653b6eb](https://github.com/tolgee/tolgee-platform/commit/653b6eb2b40f8079489a626070ffc7996a1bf99b))

## [3.216.3](https://github.com/tolgee/tolgee-platform/compare/v3.216.2...v3.216.3) (2026-08-05)


### Bug Fixes

* escape task and language names in notification emails ([#3842](https://github.com/tolgee/tolgee-platform/issues/3842)) ([e7b7a29](https://github.com/tolgee/tolgee-platform/commit/e7b7a29ca8bc6fe947b6a7ad0e1561297294e246)), closes [#1898](https://github.com/tolgee/tolgee-platform/issues/1898)

## [3.216.2](https://github.com/tolgee/tolgee-platform/compare/v3.216.1...v3.216.2) (2026-08-04)


### Bug Fixes

* default isBatch on the legacy translate endpoint under Jackson 3 ([#3840](https://github.com/tolgee/tolgee-platform/issues/3840)) ([748f7c1](https://github.com/tolgee/tolgee-platform/commit/748f7c1f3e8ab103097b5516290558b4e684fb08)), closes [#3804](https://github.com/tolgee/tolgee-platform/issues/3804)

## [3.216.1](https://github.com/tolgee/tolgee-platform/compare/v3.216.0...v3.216.1) (2026-08-04)


### Bug Fixes

* strip structural newlines from plural source in AI translator prompt ([#3830](https://github.com/tolgee/tolgee-platform/issues/3830)) ([b435134](https://github.com/tolgee/tolgee-platform/commit/b435134d8640d093865707f2e30122bcad6d8b46))

# [3.216.0](https://github.com/tolgee/tolgee-platform/compare/v3.215.0...v3.216.0) (2026-08-03)


### Features

* support Google Workspace as SSO provider ([#3837](https://github.com/tolgee/tolgee-platform/issues/3837)) ([03b144d](https://github.com/tolgee/tolgee-platform/commit/03b144d6fcaa8e66c4964812ab9449f09f596043))

# [3.215.0](https://github.com/tolgee/tolgee-platform/compare/v3.214.1...v3.215.0) (2026-07-30)


### Features

* auto-invalidate caches by value shape instead of wiping on startup ([#3813](https://github.com/tolgee/tolgee-platform/issues/3813)) ([7e1db10](https://github.com/tolgee/tolgee-platform/commit/7e1db10ceb734c412fab34cc27eccc30ff5e577c))
* Community translation v1.1 — Contributors (pitch [#3806](https://github.com/tolgee/tolgee-platform/issues/3806)) ([#3819](https://github.com/tolgee/tolgee-platform/issues/3819)) ([3232c4f](https://github.com/tolgee/tolgee-platform/commit/3232c4fe61c87759ecd30bb1fbbfc63123919acb))
* deprecate embedded postgres ahead of v4 ([#3610](https://github.com/tolgee/tolgee-platform/issues/3610)) ([3cef7ad](https://github.com/tolgee/tolgee-platform/commit/3cef7ad2fb0a878a5d9291b53892c5c6dc6930f6)), closes [tolgee/documentation#1121](https://github.com/tolgee/documentation/issues/1121) [tolgee/billing#274](https://github.com/tolgee/billing/issues/274) [#3193](https://github.com/tolgee/tolgee-platform/issues/3193)

## [3.214.1](https://github.com/tolgee/tolgee-platform/compare/v3.214.0...v3.214.1) (2026-07-23)


### Bug Fixes

* exclude soft-deleted keys from the keys/info endpoint ([#3818](https://github.com/tolgee/tolgee-platform/issues/3818)) ([dd24ad1](https://github.com/tolgee/tolgee-platform/commit/dd24ad13a50d251ac80e6206e97e4bdc69aae705)), closes [#3817](https://github.com/tolgee/tolgee-platform/issues/3817) [#3486](https://github.com/tolgee/tolgee-platform/issues/3486)
* hard-delete of a project with a default namespace fails on FK constraint ([#3810](https://github.com/tolgee/tolgee-platform/issues/3810)) ([769ae0f](https://github.com/tolgee/tolgee-platform/commit/769ae0ff37d53f0bfa9fc8b3e7abc68b13cad143)), closes [#3783](https://github.com/tolgee/tolgee-platform/issues/3783)
* prevent long language names from shrinking dashboard progress bars ([#3811](https://github.com/tolgee/tolgee-platform/issues/3811)) ([0d09306](https://github.com/tolgee/tolgee-platform/commit/0d0930698740f6320e164375d12ac00f9b0e7ff0)), closes [#3657](https://github.com/tolgee/tolgee-platform/issues/3657) [#3657](https://github.com/tolgee/tolgee-platform/issues/3657)
* purge trashed keys that have translation suggestions ([#3800](https://github.com/tolgee/tolgee-platform/issues/3800)) ([e0f4888](https://github.com/tolgee/tolgee-platform/commit/e0f48887d3aa2cca16cf2994ae3e7eb200bdb2f4))
* serialize cached enums by name instead of ordinal ([#3807](https://github.com/tolgee/tolgee-platform/issues/3807)) ([323d271](https://github.com/tolgee/tolgee-platform/commit/323d271600c9e75519eaa8ffba76b73b58aafcb9))

# [3.214.0](https://github.com/tolgee/tolgee-platform/compare/v3.213.1...v3.214.0) (2026-07-20)


### Features

* warn about invalid ICU placeholders in the editor ([#3782](https://github.com/tolgee/tolgee-platform/issues/3782)) ([95838f5](https://github.com/tolgee/tolgee-platform/commit/95838f52443efa0028b7e9317138da33bd85204e)), closes [tolgee/editor#10](https://github.com/tolgee/editor/issues/10) [tolgee/editor#10](https://github.com/tolgee/editor/issues/10)

## [3.213.1](https://github.com/tolgee/tolgee-platform/compare/v3.213.0...v3.213.1) (2026-07-20)


### Bug Fixes

* community access to public-project organizations ([#3808](https://github.com/tolgee/tolgee-platform/issues/3808)) ([6a7f73f](https://github.com/tolgee/tolgee-platform/commit/6a7f73f4811c357b09e0928816f1302f9e11c097)), closes [#3770](https://github.com/tolgee/tolgee-platform/issues/3770) [#3792](https://github.com/tolgee/tolgee-platform/issues/3792) [#3765](https://github.com/tolgee/tolgee-platform/issues/3765) [#3792](https://github.com/tolgee/tolgee-platform/issues/3792) [#3792](https://github.com/tolgee/tolgee-platform/issues/3792)
* keep websocket connection alive when a subscription is denied ([#3809](https://github.com/tolgee/tolgee-platform/issues/3809)) ([1235ad1](https://github.com/tolgee/tolgee-platform/commit/1235ad17b1d474b638f9dfe5c08dfbef03d48294)), closes [#3529](https://github.com/tolgee/tolgee-platform/issues/3529) [#3621](https://github.com/tolgee/tolgee-platform/issues/3621) [#3621](https://github.com/tolgee/tolgee-platform/issues/3621)

# [3.213.0](https://github.com/tolgee/tolgee-platform/compare/v3.212.1...v3.213.0) (2026-07-16)


### Features

* Community Translation v1 ([#3765](https://github.com/tolgee/tolgee-platform/issues/3765)) ([4a4ea3f](https://github.com/tolgee/tolgee-platform/commit/4a4ea3f55a583e8176c13c77dbd039d77aec56d5)), closes [#3770](https://github.com/tolgee/tolgee-platform/issues/3770) [#3771](https://github.com/tolgee/tolgee-platform/issues/3771) [#3776](https://github.com/tolgee/tolgee-platform/issues/3776) [#3785](https://github.com/tolgee/tolgee-platform/issues/3785) [#3774](https://github.com/tolgee/tolgee-platform/issues/3774) [#3775](https://github.com/tolgee/tolgee-platform/issues/3775) [#3770](https://github.com/tolgee/tolgee-platform/issues/3770) [#3777](https://github.com/tolgee/tolgee-platform/issues/3777) [#3792](https://github.com/tolgee/tolgee-platform/issues/3792)

## [3.212.1](https://github.com/tolgee/tolgee-platform/compare/v3.212.0...v3.212.1) (2026-07-15)


### Bug Fixes

* webhooks - don't encode URLs that already contain "%" ([#3803](https://github.com/tolgee/tolgee-platform/issues/3803)) ([0cac1cd](https://github.com/tolgee/tolgee-platform/commit/0cac1cd3a9923a8905cfce5495cbeae1802c4000)), closes [#3709](https://github.com/tolgee/tolgee-platform/issues/3709) [#3709](https://github.com/tolgee/tolgee-platform/issues/3709)

# [3.212.0](https://github.com/tolgee/tolgee-platform/compare/v3.211.4...v3.212.0) (2026-07-15)


### Features

* admin project export/import ([#3764](https://github.com/tolgee/tolgee-platform/issues/3764)) ([669d536](https://github.com/tolgee/tolgee-platform/commit/669d536fc3b20714c7a6c71a8bc42994e6b31584))

## [3.211.4](https://github.com/tolgee/tolgee-platform/compare/v3.211.3...v3.211.4) (2026-07-14)


### Bug Fixes

* keep source ICU placeholders when AI translator uses translation memory ([#3755](https://github.com/tolgee/tolgee-platform/issues/3755)) ([6eff81a](https://github.com/tolgee/tolgee-platform/commit/6eff81a7a736c1b2bbc69f8e6cba7751c773f242)), closes [#3752](https://github.com/tolgee/tolgee-platform/issues/3752) [#3752](https://github.com/tolgee/tolgee-platform/issues/3752)

## [3.211.3](https://github.com/tolgee/tolgee-platform/compare/v3.211.2...v3.211.3) (2026-07-13)


### Bug Fixes

* use key's configured plural arg name for machine translation ([#3786](https://github.com/tolgee/tolgee-platform/issues/3786)) ([453ed6b](https://github.com/tolgee/tolgee-platform/commit/453ed6b6264b805dadece30ec109148f82efb54a)), closes [#3772](https://github.com/tolgee/tolgee-platform/issues/3772)

## [3.211.2](https://github.com/tolgee/tolgee-platform/compare/v3.211.1...v3.211.2) (2026-07-13)


### Bug Fixes

* handle Sonnet 5 adaptive thinking (safe parse + send disabled) ([#3802](https://github.com/tolgee/tolgee-platform/issues/3802)) ([7d0d8e8](https://github.com/tolgee/tolgee-platform/commit/7d0d8e8941e88dd7379aa6de6643f3a516cf0ce5))

## [3.211.1](https://github.com/tolgee/tolgee-platform/compare/v3.211.0...v3.211.1) (2026-07-10)


### Bug Fixes

* recompute importable keys when import file namespace changes ([#3796](https://github.com/tolgee/tolgee-platform/issues/3796)) ([2337b86](https://github.com/tolgee/tolgee-platform/commit/2337b866b11906a4ca375d0afc5c117e77c971ba))

# [3.211.0](https://github.com/tolgee/tolgee-platform/compare/v3.210.0...v3.211.0) (2026-07-10)


### Features

* add escapeJson helper for custom AI prompts ([#3799](https://github.com/tolgee/tolgee-platform/issues/3799)) ([63991d4](https://github.com/tolgee/tolgee-platform/commit/63991d49563f76609822bf8cbfcae8b16dd4ea66)), closes [#3683](https://github.com/tolgee/tolgee-platform/issues/3683)

# [3.210.0](https://github.com/tolgee/tolgee-platform/compare/v3.209.6...v3.210.0) (2026-07-10)


### Features

* scoped search query language in translations view ([#3794](https://github.com/tolgee/tolgee-platform/issues/3794)) ([0623ea1](https://github.com/tolgee/tolgee-platform/commit/0623ea1d4e8a4eef4793c966401597db940523db))

## [3.209.6](https://github.com/tolgee/tolgee-platform/compare/v3.209.5...v3.209.6) (2026-07-09)


### Bug Fixes

* raise default LLM max tokens, drop temperature from Anthropic requests ([#3798](https://github.com/tolgee/tolgee-platform/issues/3798)) ([92913db](https://github.com/tolgee/tolgee-platform/commit/92913dbef2a54a8e91b4a1fa78e4c1895a9fe4ac)), closes [#3797](https://github.com/tolgee/tolgee-platform/issues/3797) [tolgee/deployment#755](https://github.com/tolgee/deployment/issues/755)

## [3.209.5](https://github.com/tolgee/tolgee-platform/compare/v3.209.4...v3.209.5) (2026-07-09)


### Bug Fixes

* don't fail whole machine translation job on unparseable LLM response ([#3797](https://github.com/tolgee/tolgee-platform/issues/3797)) ([6389545](https://github.com/tolgee/tolgee-platform/commit/6389545ed2aa6590b6376083cb11b238effbd446)), closes [#2092](https://github.com/tolgee/tolgee-platform/issues/2092) [#1793](https://github.com/tolgee/tolgee-platform/issues/1793)

## [3.209.4](https://github.com/tolgee/tolgee-platform/compare/v3.209.3...v3.209.4) (2026-07-08)


### Bug Fixes

* keep session open for glossary highlight lazy loading ([#3793](https://github.com/tolgee/tolgee-platform/issues/3793)) ([0a3216a](https://github.com/tolgee/tolgee-platform/commit/0a3216a792a5559735b05803d4276b035ec2a609))

## [3.209.3](https://github.com/tolgee/tolgee-platform/compare/v3.209.2...v3.209.3) (2026-07-08)


### Bug Fixes

* hide and purge projects when their organization is deleted ([#3783](https://github.com/tolgee/tolgee-platform/issues/3783)) ([779cfe3](https://github.com/tolgee/tolgee-platform/commit/779cfe37df21bd8acb8a34810bd32100f8288565))

## [3.209.2](https://github.com/tolgee/tolgee-platform/compare/v3.209.1...v3.209.2) (2026-07-07)


### Bug Fixes

* protect MT placeholders from AWS Translate mangling for Traditional Chinese ([#3779](https://github.com/tolgee/tolgee-platform/issues/3779)) ([782ce14](https://github.com/tolgee/tolgee-platform/commit/782ce14bd601db6cfc7ba9498abb5e2c5b4c544a))

## [3.209.1](https://github.com/tolgee/tolgee-platform/compare/v3.209.0...v3.209.1) (2026-07-01)


### Bug Fixes

* reject misformatted table (XLSX/CSV) imports with a clear error ([#3773](https://github.com/tolgee/tolgee-platform/issues/3773)) ([e94f8b9](https://github.com/tolgee/tolgee-platform/commit/e94f8b9721176f224e6d158ee15d890d5d354991))

# [3.209.0](https://github.com/tolgee/tolgee-platform/compare/v3.208.0...v3.209.0) (2026-07-01)


### Features

* show org name in API key project selector for multi-org users ([#3767](https://github.com/tolgee/tolgee-platform/issues/3767)) ([3af4aec](https://github.com/tolgee/tolgee-platform/commit/3af4aec3415f32941963dd685694d0bd7a5c9699))

# [3.208.0](https://github.com/tolgee/tolgee-platform/compare/v3.207.0...v3.208.0) (2026-07-01)


### Features

* bump @tginternal/editor to 1.18.0 - html entity placeholder highlighting  ([#3766](https://github.com/tolgee/tolgee-platform/issues/3766)) ([23048d5](https://github.com/tolgee/tolgee-platform/commit/23048d50e310fe7869099ab19d66da05400265de))

# [3.207.0](https://github.com/tolgee/tolgee-platform/compare/v3.206.0...v3.207.0) (2026-06-30)


### Features

* warn before saving key names with leading/trailing whitespace ([#3756](https://github.com/tolgee/tolgee-platform/issues/3756)) ([0e1c2cf](https://github.com/tolgee/tolgee-platform/commit/0e1c2cfb38a88869b65c623501b7b188de0f9e3d)), closes [#3750](https://github.com/tolgee/tolgee-platform/issues/3750) [#3359](https://github.com/tolgee/tolgee-platform/issues/3359) [#3359](https://github.com/tolgee/tolgee-platform/issues/3359) [#3750](https://github.com/tolgee/tolgee-platform/issues/3750) [#3750](https://github.com/tolgee/tolgee-platform/issues/3750) [#3359](https://github.com/tolgee/tolgee-platform/issues/3359) [#3750](https://github.com/tolgee/tolgee-platform/issues/3750)

# [3.206.0](https://github.com/tolgee/tolgee-platform/compare/v3.205.5...v3.206.0) (2026-06-29)


### Features

* expose MCP tools/list without authentication ([#3768](https://github.com/tolgee/tolgee-platform/issues/3768)) ([4bcc88c](https://github.com/tolgee/tolgee-platform/commit/4bcc88ce5177729556ee5b40766d87fccfd703fb))

## [3.205.5](https://github.com/tolgee/tolgee-platform/compare/v3.205.4...v3.205.5) (2026-06-22)


### Bug Fixes

* schedule batch chunks fairly across job types ([#3762](https://github.com/tolgee/tolgee-platform/issues/3762)) ([639fb54](https://github.com/tolgee/tolgee-platform/commit/639fb5487632c1db8c4d38070388cdeefbce5944)), closes [#3428](https://github.com/tolgee/tolgee-platform/issues/3428) [#3428](https://github.com/tolgee/tolgee-platform/issues/3428) [#3428](https://github.com/tolgee/tolgee-platform/issues/3428)

## [3.205.4](https://github.com/tolgee/tolgee-platform/compare/v3.205.3...v3.205.4) (2026-06-19)


### Bug Fixes

* dispatch Redis job-queue events in order to prevent dropped chunk retries ([#3761](https://github.com/tolgee/tolgee-platform/issues/3761)) ([64cb8dc](https://github.com/tolgee/tolgee-platform/commit/64cb8dc439ff51ce1b8db31eba559760f576efa4))

## [3.205.3](https://github.com/tolgee/tolgee-platform/compare/v3.205.2...v3.205.3) (2026-06-19)


### Bug Fixes

* patch Snyk-reported backend dependency vulnerabilities ([#3742](https://github.com/tolgee/tolgee-platform/issues/3742)) ([a83e029](https://github.com/tolgee/tolgee-platform/commit/a83e0290602a5424cb74516fb3656cb1cf413420))

## [3.205.2](https://github.com/tolgee/tolgee-platform/compare/v3.205.1...v3.205.2) (2026-06-16)


### Bug Fixes

* Validate SSO provider URLs and use SecureRandom for generated codes ([#3754](https://github.com/tolgee/tolgee-platform/issues/3754)) ([53d6980](https://github.com/tolgee/tolgee-platform/commit/53d6980275b1ffb59059a57c777ef60ea5e720ed))

## [3.205.1](https://github.com/tolgee/tolgee-platform/compare/v3.205.0...v3.205.1) (2026-06-15)


### Bug Fixes

* persist plural arg name on key import ([#3731](https://github.com/tolgee/tolgee-platform/issues/3731)) ([b833474](https://github.com/tolgee/tolgee-platform/commit/b8334746d6bffc8194534bfad19c667cd8d3f5f0)), closes [#2651](https://github.com/tolgee/tolgee-platform/issues/2651) [#3739](https://github.com/tolgee/tolgee-platform/issues/3739) [#2651](https://github.com/tolgee/tolgee-platform/issues/2651)

# [3.205.0](https://github.com/tolgee/tolgee-platform/compare/v3.204.2...v3.205.0) (2026-06-13)


### Features

* support Python brace-format placeholders in PO ([#3718](https://github.com/tolgee/tolgee-platform/issues/3718)) ([424b376](https://github.com/tolgee/tolgee-platform/commit/424b376bac523b075f09825902fe0a6de89bbe8b)), closes [#3589](https://github.com/tolgee/tolgee-platform/issues/3589)

## [3.204.2](https://github.com/tolgee/tolgee-platform/compare/v3.204.1...v3.204.2) (2026-06-11)


### Bug Fixes

* make email case-insensitive across login, signup, and invitations ([#3716](https://github.com/tolgee/tolgee-platform/issues/3716)) ([b361450](https://github.com/tolgee/tolgee-platform/commit/b361450c7d731ff70911f25d3787d443b1c579e5)), closes [#1382](https://github.com/tolgee/tolgee-platform/issues/1382) [#3461](https://github.com/tolgee/tolgee-platform/issues/3461) [#3461](https://github.com/tolgee/tolgee-platform/issues/3461) [#3461](https://github.com/tolgee/tolgee-platform/issues/3461) [#3461](https://github.com/tolgee/tolgee-platform/issues/3461)
* patch Snyk-reported webapp dependency vulnerabilities ([#3744](https://github.com/tolgee/tolgee-platform/issues/3744)) ([ac041a7](https://github.com/tolgee/tolgee-platform/commit/ac041a78a875c8240c5b73a76e00af6e24dbfd72))

## [3.204.1](https://github.com/tolgee/tolgee-platform/compare/v3.204.0...v3.204.1) (2026-06-11)


### Bug Fixes

* **import:** show all supported formats + add docs link ([#3722](https://github.com/tolgee/tolgee-platform/issues/3722)) ([c23fb4c](https://github.com/tolgee/tolgee-platform/commit/c23fb4c8e3edac4c2b8c55e5662c0e4998c2c546)), closes [#3362](https://github.com/tolgee/tolgee-platform/issues/3362) [#3356](https://github.com/tolgee/tolgee-platform/issues/3356)
* ProjectNotSelectedException in batch worker ([#3730](https://github.com/tolgee/tolgee-platform/issues/3730)) ([a7e3ce9](https://github.com/tolgee/tolgee-platform/commit/a7e3ce9e4ffbc2380d41ae97df799bf52e17d586)), closes [#3724](https://github.com/tolgee/tolgee-platform/issues/3724)
* Revert "fix: ProjectNotSelectedException in batch worker" ([#3747](https://github.com/tolgee/tolgee-platform/issues/3747)) ([877effa](https://github.com/tolgee/tolgee-platform/commit/877effaef9c596a8963f58ae7319336b297d456e)), closes [tolgee/tolgee-platform#3730](https://github.com/tolgee/tolgee-platform/issues/3730)

# [3.204.0](https://github.com/tolgee/tolgee-platform/compare/v3.203.0...v3.204.0) (2026-06-11)


### Bug Fixes

* block disposable-domain and alias-duplicate registrations ([#3740](https://github.com/tolgee/tolgee-platform/issues/3740)) ([a80bae5](https://github.com/tolgee/tolgee-platform/commit/a80bae57affc745bf56265092e952eda4a9d6065))
* patch OS-layer CVEs in the app Docker image ([#3743](https://github.com/tolgee/tolgee-platform/issues/3743)) ([0a06f4b](https://github.com/tolgee/tolgee-platform/commit/0a06f4be22a2d2a4df6ef5c0e31ef6a14929a0b4))


### Features

* add filter by description presence to key listing ([#3737](https://github.com/tolgee/tolgee-platform/issues/3737)) ([e49ce98](https://github.com/tolgee/tolgee-platform/commit/e49ce9842f94e7fde83c868cc316eb9db388350f)), closes [#3663](https://github.com/tolgee/tolgee-platform/issues/3663)

# [3.203.0](https://github.com/tolgee/tolgee-platform/compare/v3.202.0...v3.203.0) (2026-06-11)


### Features

* per-language QA on/off switch ([#3727](https://github.com/tolgee/tolgee-platform/issues/3727)) ([a6ce894](https://github.com/tolgee/tolgee-platform/commit/a6ce89484ddc7b76558d31c7c8809230eca8d7cb)), closes [#3699](https://github.com/tolgee/tolgee-platform/issues/3699)
* support EKS Pod Identity by upgrading AWS SDK to 2.46.6 ([#3741](https://github.com/tolgee/tolgee-platform/issues/3741)) ([25e5f34](https://github.com/tolgee/tolgee-platform/commit/25e5f341c3649801b199871b7882befbf76c31f3)), closes [#3735](https://github.com/tolgee/tolgee-platform/issues/3735)

# [3.202.0](https://github.com/tolgee/tolgee-platform/compare/v3.201.0...v3.202.0) (2026-06-09)


### Features

* add QA Checks and Translation Memory announcement banner ([#3738](https://github.com/tolgee/tolgee-platform/issues/3738)) ([d74913d](https://github.com/tolgee/tolgee-platform/commit/d74913db2c5fa003a2ce41d5337effe4b531e690))

# [3.201.0](https://github.com/tolgee/tolgee-platform/compare/v3.200.0...v3.201.0) (2026-06-09)


### Features

* allow local addresses for webhooks via config flag ([#3736](https://github.com/tolgee/tolgee-platform/issues/3736)) ([c35811d](https://github.com/tolgee/tolgee-platform/commit/c35811d77e949ad5940e14eea5f975e7b03c9887)), closes [#3711](https://github.com/tolgee/tolgee-platform/issues/3711)

# [3.200.0](https://github.com/tolgee/tolgee-platform/compare/v3.199.0...v3.200.0) (2026-06-09)


### Features

* plans migration ([#3216](https://github.com/tolgee/tolgee-platform/issues/3216)) ([027e35e](https://github.com/tolgee/tolgee-platform/commit/027e35ecb24179964a74364a92148fba32208272))

# [3.199.0](https://github.com/tolgee/tolgee-platform/compare/v3.198.0...v3.199.0) (2026-06-09)


### Features

* add "All/Base language only" options to translation language selector ([#3729](https://github.com/tolgee/tolgee-platform/issues/3729)) ([a5440af](https://github.com/tolgee/tolgee-platform/commit/a5440af9f0d6e4f50cb424f30f569c185c0c9e46)), closes [#3336](https://github.com/tolgee/tolgee-platform/issues/3336) [#3518](https://github.com/tolgee/tolgee-platform/issues/3518)

# [3.198.0](https://github.com/tolgee/tolgee-platform/compare/v3.197.4...v3.198.0) (2026-06-08)


### Bug Fixes

* chunk soft delete to avoid PostgreSQL parameter limit ([#3690](https://github.com/tolgee/tolgee-platform/issues/3690)) ([beed7e8](https://github.com/tolgee/tolgee-platform/commit/beed7e8016a28f47860d9015fe6b8eca3d724c0d))


### Features

* pass key context to DeepL machine translation ([#3723](https://github.com/tolgee/tolgee-platform/issues/3723)) ([77c3de4](https://github.com/tolgee/tolgee-platform/commit/77c3de4fc74e3ba1ef7cccd51dd1eb257494aa0a))

## [3.197.4](https://github.com/tolgee/tolgee-platform/compare/v3.197.3...v3.197.4) (2026-06-06)


### Bug Fixes

* Merge duplicate screenshot references during key import ([#3521](https://github.com/tolgee/tolgee-platform/issues/3521)) ([61b0f60](https://github.com/tolgee/tolgee-platform/commit/61b0f60fb6d6e2c73b7114dd9a821e81986ab495))

## [3.197.3](https://github.com/tolgee/tolgee-platform/compare/v3.197.2...v3.197.3) (2026-06-05)


### Bug Fixes

* improve handling of disabled accounts ([#3461](https://github.com/tolgee/tolgee-platform/issues/3461)) ([9a4ee73](https://github.com/tolgee/tolgee-platform/commit/9a4ee73a761743ca432d34ea279dd876b989a198)), closes [#3276](https://github.com/tolgee/tolgee-platform/issues/3276)

## [3.197.2](https://github.com/tolgee/tolgee-platform/compare/v3.197.1...v3.197.2) (2026-06-04)


### Bug Fixes

* prevent Quick Start panel from reopening after user closes it ([#3522](https://github.com/tolgee/tolgee-platform/issues/3522)) ([3ef85c0](https://github.com/tolgee/tolgee-platform/commit/3ef85c0ad22f5c763761e92a40a1e0c20eba1401))
* Show meaningful error when Content Delivery storage prune fails ([#3720](https://github.com/tolgee/tolgee-platform/issues/3720)) ([f709462](https://github.com/tolgee/tolgee-platform/commit/f709462b497824d805b9167a79d44ce3ee406611)), closes [#3715](https://github.com/tolgee/tolgee-platform/issues/3715) [#3339](https://github.com/tolgee/tolgee-platform/issues/3339)

## [3.197.1](https://github.com/tolgee/tolgee-platform/compare/v3.197.0...v3.197.1) (2026-06-03)


### Bug Fixes

* stop leaking untranslated glossary terms into AI translations ([#3705](https://github.com/tolgee/tolgee-platform/issues/3705)) ([4fb3a4c](https://github.com/tolgee/tolgee-platform/commit/4fb3a4c428bdb14133596b03f97d74c61e531b10)), closes [#3288](https://github.com/tolgee/tolgee-platform/issues/3288)

# [3.197.0](https://github.com/tolgee/tolgee-platform/compare/v3.196.1...v3.197.0) (2026-06-03)


### Bug Fixes

* bump postgres base image 13.21 → 13.23 ([#3717](https://github.com/tolgee/tolgee-platform/issues/3717)) ([7e45c07](https://github.com/tolgee/tolgee-platform/commit/7e45c07214c5cb891596a80b793de59370062d2a))


### Features

* hide QA recheck batch operation from non-privileged users ([#3703](https://github.com/tolgee/tolgee-platform/issues/3703)) ([3dcd142](https://github.com/tolgee/tolgee-platform/commit/3dcd1427ec8ffed3b8b55b45b71e852c318a9001))
* support gettext msgctxt in PO import/export and UI ([#3694](https://github.com/tolgee/tolgee-platform/issues/3694)) ([dfd7775](https://github.com/tolgee/tolgee-platform/commit/dfd77757a650dd6249ff6f1293ca307ce76c75c0)), closes [#3459](https://github.com/tolgee/tolgee-platform/issues/3459) [#3053](https://github.com/tolgee/tolgee-platform/issues/3053)

## [3.196.1](https://github.com/tolgee/tolgee-platform/compare/v3.196.0...v3.196.1) (2026-06-02)


### Bug Fixes

* ConcurrentModificationException when changing multiple tags via complex-update endpoint ([#3710](https://github.com/tolgee/tolgee-platform/issues/3710)) ([28e06eb](https://github.com/tolgee/tolgee-platform/commit/28e06ebf58d9e82749d9054c4a8e69b62eaf166e))

# [3.196.0](https://github.com/tolgee/tolgee-platform/compare/v3.195.0...v3.196.0) (2026-06-02)


### Features

* single correctable QA issue for ICU placeholders with wrong name ([#3708](https://github.com/tolgee/tolgee-platform/issues/3708)) ([34b6160](https://github.com/tolgee/tolgee-platform/commit/34b6160dc2425765b6682b451cb0441735ea10c7))

# [3.195.0](https://github.com/tolgee/tolgee-platform/compare/v3.194.0...v3.195.0) (2026-06-01)


### Features

* show distinct QA badge tooltip when checks are stale ([#3707](https://github.com/tolgee/tolgee-platform/issues/3707)) ([957db74](https://github.com/tolgee/tolgee-platform/commit/957db7407ccf579c9e1c65c8fac4e5fb9f0b8086))

# [3.194.0](https://github.com/tolgee/tolgee-platform/compare/v3.193.1...v3.194.0) (2026-05-29)


### Bug Fixes

* ignore tags, placeholders and URLs in case and special-char QA checks ([#3706](https://github.com/tolgee/tolgee-platform/issues/3706)) ([dec7341](https://github.com/tolgee/tolgee-platform/commit/dec73415a15d19ddc6e7cbbc4fce9c6f0bf5b8be))
* PO_ICU plural import should not escape ICU placeholders ([#3698](https://github.com/tolgee/tolgee-platform/issues/3698)) ([4c0fc64](https://github.com/tolgee/tolgee-platform/commit/4c0fc641258e1b9844340d45defdde384fc814b6)), closes [#3589](https://github.com/tolgee/tolgee-platform/issues/3589)


### Features

* add info tooltip to missing plural forms QA check ([#3704](https://github.com/tolgee/tolgee-platform/issues/3704)) ([55f89cd](https://github.com/tolgee/tolgee-platform/commit/55f89cd25f8eb38ef3df661cb0714271af2893b2))

## [3.193.1](https://github.com/tolgee/tolgee-platform/compare/v3.193.0...v3.193.1) (2026-05-29)


### Bug Fixes

* sanitize XML 1.0-invalid characters in TMX and translation exports ([#3702](https://github.com/tolgee/tolgee-platform/issues/3702)) ([20b17d6](https://github.com/tolgee/tolgee-platform/commit/20b17d65bddda18cf3489b6979cad3d8b7b73188)), closes [#x9](https://github.com/tolgee/tolgee-platform/issues/x9) [#x20](https://github.com/tolgee/tolgee-platform/issues/x20) [-#xD7](https://github.com/-/issues/xD7) [#xE000](https://github.com/tolgee/tolgee-platform/issues/xE000) [#x10000](https://github.com/tolgee/tolgee-platform/issues/x10000) [-#x10](https://github.com/-/issues/x10)

# [3.193.0](https://github.com/tolgee/tolgee-platform/compare/v3.192.0...v3.193.0) (2026-05-27)


### Bug Fixes

* allow API key access to get-modified-entities-by-revision endpoint ([#3697](https://github.com/tolgee/tolgee-platform/issues/3697)) ([a314585](https://github.com/tolgee/tolgee-platform/commit/a31458526989336a8c3b6b51cad0575a6f973be2)), closes [#2284](https://github.com/tolgee/tolgee-platform/issues/2284)


### Features

* announcement banner for Translation Memory management ([#3692](https://github.com/tolgee/tolgee-platform/issues/3692)) ([afde9b3](https://github.com/tolgee/tolgee-platform/commit/afde9b38d11fa2d83bb02417cef9188627399c24)), closes [tolgee/documentation#1100](https://github.com/tolgee/documentation/issues/1100)
* include projectId in webhook payload ([#3695](https://github.com/tolgee/tolgee-platform/issues/3695)) ([20f291b](https://github.com/tolgee/tolgee-platform/commit/20f291b8840764e6e0b5fd6443d104b9f1f12e45))

# [3.192.0](https://github.com/tolgee/tolgee-platform/compare/v3.191.0...v3.192.0) (2026-05-26)


### Bug Fixes

* speed up QA batch checks (branch copy, LT cache, chunk batching) ([#3670](https://github.com/tolgee/tolgee-platform/issues/3670)) ([03cceb7](https://github.com/tolgee/tolgee-platform/commit/03cceb77a9540b0b5e6819b0d961d2102394d3d3))


### Features

* drop ICU conversion toggle from import settings UI ([#3691](https://github.com/tolgee/tolgee-platform/issues/3691)) ([1624de7](https://github.com/tolgee/tolgee-platform/commit/1624de702805b4d351bb66b74e6404c8c50682b3))

# [3.191.0](https://github.com/tolgee/tolgee-platform/compare/v3.190.6...v3.191.0) (2026-05-26)


### Bug Fixes

* translation memory UI issues ([#3688](https://github.com/tolgee/tolgee-platform/issues/3688)) ([7a85203](https://github.com/tolgee/tolgee-platform/commit/7a85203852b3f5b7a4a9ad4eb02206283aacc3de))


### Features

* rework QA filter to support per-type + per-language scoping ([#3667](https://github.com/tolgee/tolgee-platform/issues/3667)) ([d492bb4](https://github.com/tolgee/tolgee-platform/commit/d492bb405c228d0c4fb8df919e3de9c4844b93b7))

## [3.190.6](https://github.com/tolgee/tolgee-platform/compare/v3.190.5...v3.190.6) (2026-05-26)


### Bug Fixes

* prevent branch merge from dropping translation updates ([#3625](https://github.com/tolgee/tolgee-platform/issues/3625)) ([13f45a0](https://github.com/tolgee/tolgee-platform/commit/13f45a08946403286d4d54059b6abb9eba5fbf8c))

## [3.190.5](https://github.com/tolgee/tolgee-platform/compare/v3.190.4...v3.190.5) (2026-05-25)


### Bug Fixes

* correctly order ICU exact-match plural selectors (=0, =1) ([#3681](https://github.com/tolgee/tolgee-platform/issues/3681)) ([7397db8](https://github.com/tolgee/tolgee-platform/commit/7397db8f1a21503b06cb4a15e1b3c9146c362f0d)), closes [#3267](https://github.com/tolgee/tolgee-platform/issues/3267) [#3548](https://github.com/tolgee/tolgee-platform/issues/3548)
* replace QA badge stale spinner with static dots icon ([#3677](https://github.com/tolgee/tolgee-platform/issues/3677)) ([5e7d3fa](https://github.com/tolgee/tolgee-platform/commit/5e7d3fa8e112dbe74ab13906ef830bcd9ab3a2ca))
* wrap StyledHelpIcon in Box to enable Tooltip on hover ([#3647](https://github.com/tolgee/tolgee-platform/issues/3647)) ([02de2d6](https://github.com/tolgee/tolgee-platform/commit/02de2d6742843729be23335930fb999657a68c86)), closes [#3646](https://github.com/tolgee/tolgee-platform/issues/3646)

## [3.190.4](https://github.com/tolgee/tolgee-platform/compare/v3.190.3...v3.190.4) (2026-05-22)


### Bug Fixes

* update outdated CSV format help link in glossary import dialog ([#3674](https://github.com/tolgee/tolgee-platform/issues/3674)) ([5618493](https://github.com/tolgee/tolgee-platform/commit/56184930351b157802f75b8e5fba33aeb86bac5b))

## [3.190.3](https://github.com/tolgee/tolgee-platform/compare/v3.190.2...v3.190.3) (2026-05-21)


### Bug Fixes

* do not flag missing terminal punctuation in GrammarCheck ([#3673](https://github.com/tolgee/tolgee-platform/issues/3673)) ([b9f5f23](https://github.com/tolgee/tolgee-platform/commit/b9f5f236643b04230c0c2d451863aed061d0e34b))

## [3.190.2](https://github.com/tolgee/tolgee-platform/compare/v3.190.1...v3.190.2) (2026-05-21)


### Bug Fixes

* orphan batch job redis locks ([#3675](https://github.com/tolgee/tolgee-platform/issues/3675)) ([bb21d52](https://github.com/tolgee/tolgee-platform/commit/bb21d5254d64448058001f4cf3922560c0c8b1ac))
* performance of import ([#3629](https://github.com/tolgee/tolgee-platform/issues/3629)) ([223c509](https://github.com/tolgee/tolgee-platform/commit/223c509b7ffc6cc60fe77751f624088157abf498))

## [3.190.1](https://github.com/tolgee/tolgee-platform/compare/v3.190.0...v3.190.1) (2026-05-21)


### Bug Fixes

* TM suggestion panel overflowing its container & e2e tests fixes ([#3678](https://github.com/tolgee/tolgee-platform/issues/3678)) ([e15fb47](https://github.com/tolgee/tolgee-platform/commit/e15fb47adf2dbb06bc2090587554494151f3510f)), closes [#3596](https://github.com/tolgee/tolgee-platform/issues/3596)


### Performance Improvements

* filter entity pre-commit events by entity type at dispatch ([#3669](https://github.com/tolgee/tolgee-platform/issues/3669)) ([9c29a0b](https://github.com/tolgee/tolgee-platform/commit/9c29a0bc20c3200b4acf07bd1af8e1f72d11a143))

# [3.190.0](https://github.com/tolgee/tolgee-platform/compare/v3.189.0...v3.190.0) (2026-05-20)


### Features

* Translation Memory Management ([#3596](https://github.com/tolgee/tolgee-platform/issues/3596)) ([f8c8129](https://github.com/tolgee/tolgee-platform/commit/f8c8129c370fcafada4a2f30058caa056a3bc596))

# [3.189.0](https://github.com/tolgee/tolgee-platform/compare/v3.188.1...v3.189.0) (2026-05-20)


### Bug Fixes

* handle ICU plural # in QA checks ([#3664](https://github.com/tolgee/tolgee-platform/issues/3664)) ([0315ed4](https://github.com/tolgee/tolgee-platform/commit/0315ed4a6214760e20fe43df21be8c33925e91b5))


### Features

* defer usage invoices below 5 EUR with carry-over ([#3525](https://github.com/tolgee/tolgee-platform/issues/3525)) ([27de8a2](https://github.com/tolgee/tolgee-platform/commit/27de8a2419ced2aa10fdf77c733ea04b2e3ab0fd))

## [3.188.1](https://github.com/tolgee/tolgee-platform/compare/v3.188.0...v3.188.1) (2026-05-19)


### Bug Fixes

* migrate stale QA_EMPTY_PLURAL_VARIANT rows to new enum ([#3672](https://github.com/tolgee/tolgee-platform/issues/3672)) ([b4ef2c4](https://github.com/tolgee/tolgee-platform/commit/b4ef2c46c67a6c0b3e73df1515992bf0a741a00f)), closes [#3660](https://github.com/tolgee/tolgee-platform/issues/3660)

# [3.188.0](https://github.com/tolgee/tolgee-platform/compare/v3.187.0...v3.188.0) (2026-05-18)


### Bug Fixes

* pass URI to RestTemplate in Bunny cache purge  ([#3671](https://github.com/tolgee/tolgee-platform/issues/3671)) ([98a904c](https://github.com/tolgee/tolgee-platform/commit/98a904c0f613b36c55dbc8b3f1589bfad857f221))


### Features

* split EMPTY_TRANSLATION QA check into two checks ([#3660](https://github.com/tolgee/tolgee-platform/issues/3660)) ([98416a6](https://github.com/tolgee/tolgee-platform/commit/98416a62ced572183e6349f2df2777c1aa54e589))

# [3.187.0](https://github.com/tolgee/tolgee-platform/compare/v3.186.2...v3.187.0) (2026-05-18)


### Bug Fixes

* run doubled-spaces QA check on base translation and filter placeholders/HTML ([#3656](https://github.com/tolgee/tolgee-platform/issues/3656)) ([288eac2](https://github.com/tolgee/tolgee-platform/commit/288eac21f5c75b57604a99c0f76db55f642d4b3d))


### Features

* reorganize QA check categories into TEXT and TECHNICAL ([#3655](https://github.com/tolgee/tolgee-platform/issues/3655)) ([4c78dca](https://github.com/tolgee/tolgee-platform/commit/4c78dca81ad051ec44d274c2cc0ef11ac736eda1))
* show language flag in QA stats popup header ([#3659](https://github.com/tolgee/tolgee-platform/issues/3659)) ([a210010](https://github.com/tolgee/tolgee-platform/commit/a210010363938679c8904f4fb8f7989a50dc86b4))
* show QA issues for all plural variants in the side panel ([#3661](https://github.com/tolgee/tolgee-platform/issues/3661)) ([a180c6b](https://github.com/tolgee/tolgee-platform/commit/a180c6bdce78432179dde73851ff8da02e5164a7))

## [3.186.2](https://github.com/tolgee/tolgee-platform/compare/v3.186.1...v3.186.2) (2026-05-13)


### Bug Fixes

* separate source and target language lists for MT providers ([#3662](https://github.com/tolgee/tolgee-platform/issues/3662)) ([a340108](https://github.com/tolgee/tolgee-platform/commit/a3401086cf373b83498cfec71fd78ec7d3997873)), closes [#3643](https://github.com/tolgee/tolgee-platform/issues/3643)

## [3.186.1](https://github.com/tolgee/tolgee-platform/compare/v3.186.0...v3.186.1) (2026-05-13)


### Bug Fixes

* refresh language stats after QA batch job rerun ([#3638](https://github.com/tolgee/tolgee-platform/issues/3638)) ([95cb9d9](https://github.com/tolgee/tolgee-platform/commit/95cb9d925d2cc8ebe580077f5d1c7fb45479674a))

# [3.186.0](https://github.com/tolgee/tolgee-platform/compare/v3.185.0...v3.186.0) (2026-05-13)


### Features

* filter for translations with stale QA checks + QA checks testing framework improvements ([#3649](https://github.com/tolgee/tolgee-platform/issues/3649)) ([96761da](https://github.com/tolgee/tolgee-platform/commit/96761da323fb90203c4b687aded9c2e8f8aac9ac))

# [3.185.0](https://github.com/tolgee/tolgee-platform/compare/v3.184.5...v3.185.0) (2026-05-12)


### Bug Fixes

* truncate QA preview for longer translations ([#3639](https://github.com/tolgee/tolgee-platform/issues/3639)) ([db288c7](https://github.com/tolgee/tolgee-platform/commit/db288c73eebdea42551ffddec4f1d8cf8428f5ad))


### Features

* add per-call metric for MT provider latency ([#3634](https://github.com/tolgee/tolgee-platform/issues/3634)) ([c480be0](https://github.com/tolgee/tolgee-platform/commit/c480be06c720d70d8e4bd9b070fa1dcc54b51bd5))

## [3.184.5](https://github.com/tolgee/tolgee-platform/compare/v3.184.4...v3.184.5) (2026-05-11)


### Bug Fixes

* avoid Repeated Words QA check false positives ([#3641](https://github.com/tolgee/tolgee-platform/issues/3641)) ([a0dbb9b](https://github.com/tolgee/tolgee-platform/commit/a0dbb9b0140e9141002a084adf910c5685152b15))
* reorder project settings tabs (Advanced before QA Checks) ([#3654](https://github.com/tolgee/tolgee-platform/issues/3654)) ([9ebaa84](https://github.com/tolgee/tolgee-platform/commit/9ebaa844799570de91a1771a9c5c744bf27e7e6c))

## [3.184.4](https://github.com/tolgee/tolgee-platform/compare/v3.184.3...v3.184.4) (2026-05-11)


### Bug Fixes

* open Context Data tab by default on the AI page ([#3630](https://github.com/tolgee/tolgee-platform/issues/3630)) ([7f79ebc](https://github.com/tolgee/tolgee-platform/commit/7f79ebcfb132459b9ee50521e80673c41c314ec2))

## [3.184.3](https://github.com/tolgee/tolgee-platform/compare/v3.184.2...v3.184.3) (2026-05-11)


### Bug Fixes

* match MT language tags case-insensitively ([#3643](https://github.com/tolgee/tolgee-platform/issues/3643)) ([1a7a81b](https://github.com/tolgee/tolgee-platform/commit/1a7a81b338b52c43e75b16756b55f9161f2bb5fa)), closes [#3636](https://github.com/tolgee/tolgee-platform/issues/3636)

## [3.184.2](https://github.com/tolgee/tolgee-platform/compare/v3.184.1...v3.184.2) (2026-05-07)


### Performance Improvements

* batch-load keys in tag-complex, avoid loading full entity graphs ([#3624](https://github.com/tolgee/tolgee-platform/issues/3624)) ([6765b0e](https://github.com/tolgee/tolgee-platform/commit/6765b0e661fa82894fbc9630bd8716f2d9ff5fb9))

## [3.184.1](https://github.com/tolgee/tolgee-platform/compare/v3.184.0...v3.184.1) (2026-05-07)


### Bug Fixes

* classify small QA-check jobs as FAST ([#3640](https://github.com/tolgee/tolgee-platform/issues/3640)) ([5a7c849](https://github.com/tolgee/tolgee-platform/commit/5a7c8497448d5fcdb3fa24d54a429f70e9ab7ed2))

# [3.184.0](https://github.com/tolgee/tolgee-platform/compare/v3.183.5...v3.184.0) (2026-05-06)


### Features

* add tooltips to S3 storage form fields ([#3637](https://github.com/tolgee/tolgee-platform/issues/3637)) ([176633b](https://github.com/tolgee/tolgee-platform/commit/176633bbd27b5e3b0e9ec037bb4cbf815ff92263))

## [3.183.5](https://github.com/tolgee/tolgee-platform/compare/v3.183.4...v3.183.5) (2026-05-05)


### Bug Fixes

* debounce QA-issue websocket events to avoid translations view freeze ([#3632](https://github.com/tolgee/tolgee-platform/issues/3632)) ([8794c20](https://github.com/tolgee/tolgee-platform/commit/8794c20de65f0a78ee4f8a161cc56f063d7363e8))

## [3.183.4](https://github.com/tolgee/tolgee-platform/compare/v3.183.3...v3.183.4) (2026-05-05)


### Bug Fixes

* chunk key id batches in delete-keys job ([#3623](https://github.com/tolgee/tolgee-platform/issues/3623)) ([0836e06](https://github.com/tolgee/tolgee-platform/commit/0836e0632269875cd2c1e746f276c592213a9545))


### Performance Improvements

* chunk bulk batch-job processors at 5000 items ([#3633](https://github.com/tolgee/tolgee-platform/issues/3633)) ([0291962](https://github.com/tolgee/tolgee-platform/commit/0291962998dfc5f9bc8e4fdbfe4a2bc394d743cb))

## [3.183.3](https://github.com/tolgee/tolgee-platform/compare/v3.183.2...v3.183.3) (2026-05-03)


### Bug Fixes

* roll back TM suggestion query optimizations ([#3631](https://github.com/tolgee/tolgee-platform/issues/3631)) ([374e3c8](https://github.com/tolgee/tolgee-platform/commit/374e3c8a810fdda2cc27c6593af9d01f4582ddd7))

## [3.183.2](https://github.com/tolgee/tolgee-platform/compare/v3.183.1...v3.183.2) (2026-04-30)


### Bug Fixes

* allow agency invitations to be accepted by any user ([#3628](https://github.com/tolgee/tolgee-platform/issues/3628)) ([0677f61](https://github.com/tolgee/tolgee-platform/commit/0677f6167ebe8379022de070d6bfc5078eba406d)), closes [#3605](https://github.com/tolgee/tolgee-platform/issues/3605)

## [3.183.1](https://github.com/tolgee/tolgee-platform/compare/v3.183.0...v3.183.1) (2026-04-29)


### Bug Fixes

* QueryBase perf optimization  ([#3595](https://github.com/tolgee/tolgee-platform/issues/3595)) ([6854d66](https://github.com/tolgee/tolgee-platform/commit/6854d664bc20a6d3437d23446935f12e7e8d5e1b))

# [3.183.0](https://github.com/tolgee/tolgee-platform/compare/v3.182.1...v3.183.0) (2026-04-28)


### Bug Fixes

* skip Sentry reports for expected user-config errors ([#3626](https://github.com/tolgee/tolgee-platform/issues/3626)) ([58df795](https://github.com/tolgee/tolgee-platform/commit/58df795ce3e9564eb28fd3529943f43c84b6c298))


### Features

* add missing error code translations ([#3497](https://github.com/tolgee/tolgee-platform/issues/3497)) ([d9f5804](https://github.com/tolgee/tolgee-platform/commit/d9f5804b5dc4c28d72a91ba655b3f1e13282bdf8))

## [3.182.1](https://github.com/tolgee/tolgee-platform/compare/v3.182.0...v3.182.1) (2026-04-28)


### Bug Fixes

* bind email-targeted invitations to the invitee's email ([#3605](https://github.com/tolgee/tolgee-platform/issues/3605)) ([a1a1090](https://github.com/tolgee/tolgee-platform/commit/a1a1090fda327fd13fe67621cbdb82c3ee1632f2))

# [3.182.0](https://github.com/tolgee/tolgee-platform/compare/v3.181.4...v3.182.0) (2026-04-28)


### Features

* auto-disable webhooks after persistent failures ([#3587](https://github.com/tolgee/tolgee-platform/issues/3587)) ([5052cd1](https://github.com/tolgee/tolgee-platform/commit/5052cd1bde0d67938f99852c13a6deca46338df9))

## [3.181.4](https://github.com/tolgee/tolgee-platform/compare/v3.181.3...v3.181.4) (2026-04-27)


### Performance Improvements

* drop statement_timeout on TM suggestion queries ([#3615](https://github.com/tolgee/tolgee-platform/issues/3615)) ([07cc841](https://github.com/tolgee/tolgee-platform/commit/07cc84190ab3a9fd95a646e4d9b0d501399e643a))

## [3.181.3](https://github.com/tolgee/tolgee-platform/compare/v3.181.2...v3.181.3) (2026-04-27)


### Bug Fixes

* allow editing content delivery config on projects with branching disabled ([#3622](https://github.com/tolgee/tolgee-platform/issues/3622)) ([1da8d67](https://github.com/tolgee/tolgee-platform/commit/1da8d677447c79838c7d6ccd04ea5e3828b79e90))

## [3.181.2](https://github.com/tolgee/tolgee-platform/compare/v3.181.1...v3.181.2) (2026-04-27)


### Bug Fixes

* refresh language stats on all branches touched by QA batch job ([#3603](https://github.com/tolgee/tolgee-platform/issues/3603)) ([8efe23d](https://github.com/tolgee/tolgee-platform/commit/8efe23db11bfc2eac2422bc2976e28226c655012))

## [3.181.1](https://github.com/tolgee/tolgee-platform/compare/v3.181.0...v3.181.1) (2026-04-23)


### Bug Fixes

* allow paired void-element tags like <br></br> in HTML QA check ([#3618](https://github.com/tolgee/tolgee-platform/issues/3618)) ([a9b8580](https://github.com/tolgee/tolgee-platform/commit/a9b8580a62d95ffa4a4336137cbe85e0cdeb3651))
* do not show QaBadge when QA checks are disabled for the project ([#3619](https://github.com/tolgee/tolgee-platform/issues/3619)) ([36a0c32](https://github.com/tolgee/tolgee-platform/commit/36a0c32172e06f6d156206af24f46b37a2ddee41))
* hide QA checks filter when QA checks are disabled for the project ([#3617](https://github.com/tolgee/tolgee-platform/issues/3617)) ([a8881b6](https://github.com/tolgee/tolgee-platform/commit/a8881b6bb5f320f80e1f6e279bb9d362f0f3c7c5))

# [3.181.0](https://github.com/tolgee/tolgee-platform/compare/v3.180.3...v3.181.0) (2026-04-22)


### Bug Fixes

* TOTP clock-drift tolerance with replay prevention ([#3601](https://github.com/tolgee/tolgee-platform/issues/3601)) ([3ea00ff](https://github.com/tolgee/tolgee-platform/commit/3ea00ff50f4add32f81c049aa7335033c0d04c2a))


### Features

* ungate AI context data for free plan users ([#3598](https://github.com/tolgee/tolgee-platform/issues/3598)) ([6366165](https://github.com/tolgee/tolgee-platform/commit/6366165c242b6a0f9f493c8a6d3f28afbdda6ba3)), closes [#3583](https://github.com/tolgee/tolgee-platform/issues/3583)

## [3.180.3](https://github.com/tolgee/tolgee-platform/compare/v3.180.2...v3.180.3) (2026-04-21)


### Performance Improvements

* best of both worlds for translation memory suggestion queries ([#3540](https://github.com/tolgee/tolgee-platform/issues/3540)) ([29a5581](https://github.com/tolgee/tolgee-platform/commit/29a5581b54d936c5f6f4420ea64bf0cd02f90784))

## [3.180.2](https://github.com/tolgee/tolgee-platform/compare/v3.180.1...v3.180.2) (2026-04-21)


### Bug Fixes

* handle TYPE_CUSTOM images in screenshot upload ([#3613](https://github.com/tolgee/tolgee-platform/issues/3613)) ([09ca50c](https://github.com/tolgee/tolgee-platform/commit/09ca50c03c1566d6019f70beb9faaeac308e73e0))


### Performance Improvements

* use readOnly transactions for pure-read service methods ([#3608](https://github.com/tolgee/tolgee-platform/issues/3608)) ([86553c2](https://github.com/tolgee/tolgee-platform/commit/86553c2abfe2b29529db2341e01629b225f100fd))

## [3.180.1](https://github.com/tolgee/tolgee-platform/compare/v3.180.0...v3.180.1) (2026-04-16)


### Bug Fixes

* avoid loading full keyMetas collection when deleting tagged keys ([#3568](https://github.com/tolgee/tolgee-platform/issues/3568)) ([fa477e4](https://github.com/tolgee/tolgee-platform/commit/fa477e49d17d37039c85b190cbedd4aaa7ed3cd3)), closes [#3567](https://github.com/tolgee/tolgee-platform/issues/3567)


### Performance Improvements

* remove successTargets list from Redis batch job state ([#3593](https://github.com/tolgee/tolgee-platform/issues/3593)) ([2affc07](https://github.com/tolgee/tolgee-platform/commit/2affc07cf0f70227daedbbbdc6c0a614a01459c9))

# [3.180.0](https://github.com/tolgee/tolgee-platform/compare/v3.179.5...v3.180.0) (2026-04-15)


### Features

* refactor work with spring boot test context ([#3561](https://github.com/tolgee/tolgee-platform/issues/3561)) ([67e06bf](https://github.com/tolgee/tolgee-platform/commit/67e06bf1d4baea75c000c742bb5934240dcc561f))

## [3.179.5](https://github.com/tolgee/tolgee-platform/compare/v3.179.4...v3.179.5) (2026-04-15)


### Bug Fixes

* email verification bugs on email change and resend ([#3604](https://github.com/tolgee/tolgee-platform/issues/3604)) ([bb1c0e2](https://github.com/tolgee/tolgee-platform/commit/bb1c0e20fd4b84359b7e84f3970e59c02558b400))

## [3.179.4](https://github.com/tolgee/tolgee-platform/compare/v3.179.3...v3.179.4) (2026-04-14)


### Performance Improvements

* fix O(n) CPU spike in BatchJobChunkExecutionQueue with large queues ([#3566](https://github.com/tolgee/tolgee-platform/issues/3566)) ([4c269a2](https://github.com/tolgee/tolgee-platform/commit/4c269a281f45eb21a6fb33434072b0cf2089688f))

## [3.179.3](https://github.com/tolgee/tolgee-platform/compare/v3.179.2...v3.179.3) (2026-04-10)


### Bug Fixes

* throttle concurrent LanguageTool requests and raise read timeout ([#3602](https://github.com/tolgee/tolgee-platform/issues/3602)) ([bbcd037](https://github.com/tolgee/tolgee-platform/commit/bbcd037cc386767e7a9908c99b5db44fb75bc150))

## [3.179.2](https://github.com/tolgee/tolgee-platform/compare/v3.179.1...v3.179.2) (2026-04-10)


### Bug Fixes

* save Translation before persisting QA issues ([#3599](https://github.com/tolgee/tolgee-platform/issues/3599)) ([7bbd296](https://github.com/tolgee/tolgee-platform/commit/7bbd2964533b8be0d8861753b7ee45b451140e9a))

## [3.179.1](https://github.com/tolgee/tolgee-platform/compare/v3.179.0...v3.179.1) (2026-04-09)


### Bug Fixes

* better placholder support in prompt ([e865315](https://github.com/tolgee/tolgee-platform/commit/e865315fb4313b4041792c46d5222db7587a9ba6))

# [3.179.0](https://github.com/tolgee/tolgee-platform/compare/v3.178.1...v3.179.0) (2026-04-09)


### Features

* QA checks for translations ([#3479](https://github.com/tolgee/tolgee-platform/issues/3479)) ([e980e46](https://github.com/tolgee/tolgee-platform/commit/e980e46b6ad04bf62aeefc2466a04aa6d1fdee86)), closes [/github.com/tolgee/tolgee-platform/issues/2858#issuecomment-2854519407](https://github.com//github.com/tolgee/tolgee-platform/issues/2858/issues/issuecomment-2854519407)

## [3.178.1](https://github.com/tolgee/tolgee-platform/compare/v3.178.0...v3.178.1) (2026-04-07)


### Bug Fixes

* optimize interaction with redis for batch jobs  ([#3578](https://github.com/tolgee/tolgee-platform/issues/3578)) ([e704b7e](https://github.com/tolgee/tolgee-platform/commit/e704b7ed4aa3c1eef969bc4e9e3370525377e29d))

# [3.178.0](https://github.com/tolgee/tolgee-platform/compare/v3.177.1...v3.178.0) (2026-04-07)


### Bug Fixes

* don't retry batch items when entity is deleted ([#3592](https://github.com/tolgee/tolgee-platform/issues/3592)) ([a6d261d](https://github.com/tolgee/tolgee-platform/commit/a6d261d39710a3536bc512f20eb1427d578a1af4))


### Features

* add announcement for Branching feature ([#3588](https://github.com/tolgee/tolgee-platform/issues/3588)) ([e6d6002](https://github.com/tolgee/tolgee-platform/commit/e6d6002e3cbc43c70ffac49327198c5e440951e8))

## [3.177.1](https://github.com/tolgee/tolgee-platform/compare/v3.177.0...v3.177.1) (2026-04-02)


### Performance Improvements

* drop project_id and organization_id from batch job metrics ([#3581](https://github.com/tolgee/tolgee-platform/issues/3581)) ([bddd62b](https://github.com/tolgee/tolgee-platform/commit/bddd62b711477bce375ec8745a1ea1715614381e))

# [3.177.0](https://github.com/tolgee/tolgee-platform/compare/v3.176.0...v3.177.0) (2026-04-01)


### Features

* add trialing filter to admin subscriptions view ([#3553](https://github.com/tolgee/tolgee-platform/issues/3553)) ([d111f7a](https://github.com/tolgee/tolgee-platform/commit/d111f7a574c00835e7097f5ccc9a560138144a74))

# [3.176.0](https://github.com/tolgee/tolgee-platform/compare/v3.175.2...v3.176.0) (2026-03-31)


### Features

* show deleted organizations in admin subscriptions view ([#3552](https://github.com/tolgee/tolgee-platform/issues/3552)) ([08a621d](https://github.com/tolgee/tolgee-platform/commit/08a621d55d46c4629b447ebe32960ba4e15f250a))

## [3.175.2](https://github.com/tolgee/tolgee-platform/compare/v3.175.1...v3.175.2) (2026-03-31)


### Bug Fixes

* correct pre-translate batch progress total items count ([#3575](https://github.com/tolgee/tolgee-platform/issues/3575)) ([e5e6d56](https://github.com/tolgee/tolgee-platform/commit/e5e6d5617e698be322c02304e2df9ec76fe80b3e)), closes [#3573](https://github.com/tolgee/tolgee-platform/issues/3573)

## [3.175.1](https://github.com/tolgee/tolgee-platform/compare/v3.175.0...v3.175.1) (2026-03-27)


### Bug Fixes

* always convert screenshots to PNG before sending to LLM providers ([#3572](https://github.com/tolgee/tolgee-platform/issues/3572)) ([7ea752f](https://github.com/tolgee/tolgee-platform/commit/7ea752f1685040bb9327daa72ebfd6b30cb38e68))
* update Spring Boot 3.5.9, Hibernate 6.6.5 ([#3413](https://github.com/tolgee/tolgee-platform/issues/3413)) ([8999659](https://github.com/tolgee/tolgee-platform/commit/89996591ac26585b0138301526b4e8adf95bc222))

# [3.175.0](https://github.com/tolgee/tolgee-platform/compare/v3.174.1...v3.175.0) (2026-03-27)


### Features

* skip credit consumption during admin access ([#3555](https://github.com/tolgee/tolgee-platform/issues/3555)) ([8a54b0e](https://github.com/tolgee/tolgee-platform/commit/8a54b0e2911fa6df3b6c59963ba28aa460221b22)), closes [#3523](https://github.com/tolgee/tolgee-platform/issues/3523)

## [3.174.1](https://github.com/tolgee/tolgee-platform/compare/v3.174.0...v3.174.1) (2026-03-26)


### Bug Fixes

* Add Uyghur (ug) to RTL language list ([#3556](https://github.com/tolgee/tolgee-platform/issues/3556)) ([77da564](https://github.com/tolgee/tolgee-platform/commit/77da564994d8b23f4c057ddd23ce061d00b06d0f)), closes [#3524](https://github.com/tolgee/tolgee-platform/issues/3524)

# [3.174.0](https://github.com/tolgee/tolgee-platform/compare/v3.173.4...v3.174.0) (2026-03-25)


### Features

* add self-hosted plans placeholder ([#3560](https://github.com/tolgee/tolgee-platform/issues/3560)) ([7d1e31e](https://github.com/tolgee/tolgee-platform/commit/7d1e31e95f27518974bf153665d52f56b55b705c))

## [3.173.4](https://github.com/tolgee/tolgee-platform/compare/v3.173.3...v3.173.4) (2026-03-24)


### Bug Fixes

* use proper PNG compression in ScreenshotKeysHighlighter ([#3558](https://github.com/tolgee/tolgee-platform/issues/3558)) ([5058c8b](https://github.com/tolgee/tolgee-platform/commit/5058c8b01a39e10e3afcceda803fab02061970b0)), closes [#3534](https://github.com/tolgee/tolgee-platform/issues/3534)

## [3.173.3](https://github.com/tolgee/tolgee-platform/compare/v3.173.2...v3.173.3) (2026-03-23)


### Bug Fixes

* preventive security improvements ([#3544](https://github.com/tolgee/tolgee-platform/issues/3544)) ([d7047f3](https://github.com/tolgee/tolgee-platform/commit/d7047f3e70817a2d3529fc4af75b6673be42e58a))

## [3.173.2](https://github.com/tolgee/tolgee-platform/compare/v3.173.1...v3.173.2) (2026-03-23)


### Bug Fixes

* batch IN clause in LanguageStatsListener to avoid PostgreSQL parameter limit ([#3506](https://github.com/tolgee/tolgee-platform/issues/3506)) ([dc39f6a](https://github.com/tolgee/tolgee-platform/commit/dc39f6abbca00d57bd6aa0bfd04acb0af3da36bf))

## [3.173.1](https://github.com/tolgee/tolgee-platform/compare/v3.173.0...v3.173.1) (2026-03-20)


### Bug Fixes

* preserve websocket subscriptions on disconnect ([#3550](https://github.com/tolgee/tolgee-platform/issues/3550)) ([cd3147b](https://github.com/tolgee/tolgee-platform/commit/cd3147bf906d41a984485a3be741aa7ce9839370)), closes [#3329](https://github.com/tolgee/tolgee-platform/issues/3329)

# [3.173.0](https://github.com/tolgee/tolgee-platform/compare/v3.172.3...v3.173.0) (2026-03-20)


### Features

* improve LLM provider pricing dialog ([#3543](https://github.com/tolgee/tolgee-platform/issues/3543)) ([eae5f1a](https://github.com/tolgee/tolgee-platform/commit/eae5f1a8059b56c36e90a18783fbe1b25ecc5857))

## [3.172.3](https://github.com/tolgee/tolgee-platform/compare/v3.172.2...v3.172.3) (2026-03-19)


### Bug Fixes

* clean docker build dir before copying to prevent duplicate JARs ([#3547](https://github.com/tolgee/tolgee-platform/issues/3547)) ([a1fcba8](https://github.com/tolgee/tolgee-platform/commit/a1fcba8a4c3c2d167ee101c9e3a1862504f646e1))
* use kebab-case input name in billing dispatch ([#3546](https://github.com/tolgee/tolgee-platform/issues/3546)) ([0470edc](https://github.com/tolgee/tolgee-platform/commit/0470edc9e58a3571662a5a0aeef81ce0623f4940))

## [3.172.2](https://github.com/tolgee/tolgee-platform/compare/v3.172.1...v3.172.2) (2026-03-18)


### Bug Fixes

* remove useless warning and fix tag remove icon ([#3542](https://github.com/tolgee/tolgee-platform/issues/3542)) ([51d85bb](https://github.com/tolgee/tolgee-platform/commit/51d85bb5d22036ff8fe77463229bdc1a53a34070))

## [3.172.1](https://github.com/tolgee/tolgee-platform/compare/v3.172.0...v3.172.1) (2026-03-18)


### Performance Improvements

* optimize translation memory query for large datasets ([#3537](https://github.com/tolgee/tolgee-platform/issues/3537)) ([0d08a40](https://github.com/tolgee/tolgee-platform/commit/0d08a40db47c91c742a39cbd7d639bd3c438959b)), closes [#3517](https://github.com/tolgee/tolgee-platform/issues/3517)

# [3.172.0](https://github.com/tolgee/tolgee-platform/compare/v3.171.0...v3.172.0) (2026-03-18)


### Features

* add configurable batch job type exclusivity overrides ([#3538](https://github.com/tolgee/tolgee-platform/issues/3538)) ([84e6ca2](https://github.com/tolgee/tolgee-platform/commit/84e6ca2c80dd3b91328cf0a8af16d3cbb7518eb9)), closes [#3482](https://github.com/tolgee/tolgee-platform/issues/3482)

# [3.171.0](https://github.com/tolgee/tolgee-platform/compare/v3.170.0...v3.171.0) (2026-03-18)


### Features

* well designed transactional e-mails ([#3375](https://github.com/tolgee/tolgee-platform/issues/3375)) ([7afd04c](https://github.com/tolgee/tolgee-platform/commit/7afd04c8989143fe38608997a9e479324fdb3253)), closes [#2710](https://github.com/tolgee/tolgee-platform/issues/2710) [#2707](https://github.com/tolgee/tolgee-platform/issues/2707)

# [3.170.0](https://github.com/tolgee/tolgee-platform/compare/v3.169.0...v3.170.0) (2026-03-17)


### Features

* add branching support to resolvable import endpoints ([#3532](https://github.com/tolgee/tolgee-platform/issues/3532)) ([e34155a](https://github.com/tolgee/tolgee-platform/commit/e34155ad6b4a91c229d5c5fa3fd3bb47f2ae3f36))

# [3.169.0](https://github.com/tolgee/tolgee-platform/compare/v3.168.1...v3.169.0) (2026-03-17)


### Features

* add branchingEnabled to API key endpoint (chrome-extension) ([#3536](https://github.com/tolgee/tolgee-platform/issues/3536)) ([2533a0a](https://github.com/tolgee/tolgee-platform/commit/2533a0a5e498c22ec0db088125dc88326d6e3b06))

## [3.168.1](https://github.com/tolgee/tolgee-platform/compare/v3.168.0...v3.168.1) (2026-03-17)


### Performance Improvements

* replace Criteria API with native CTE query in LanguageStatsProvider ([#3516](https://github.com/tolgee/tolgee-platform/issues/3516)) ([bd7b63d](https://github.com/tolgee/tolgee-platform/commit/bd7b63da89822441a5d326aa8bf433664682feca))

# [3.168.0](https://github.com/tolgee/tolgee-platform/compare/v3.167.3...v3.168.0) (2026-03-16)


### Features

* add character limit for translation keys ([#3284](https://github.com/tolgee/tolgee-platform/issues/3284)) ([#3509](https://github.com/tolgee/tolgee-platform/issues/3509)) ([a993a1b](https://github.com/tolgee/tolgee-platform/commit/a993a1b31402f234782904f82fcebf650334c5c8))

## [3.167.3](https://github.com/tolgee/tolgee-platform/compare/v3.167.2...v3.167.3) (2026-03-16)


### Bug Fixes

* optimize org stats count queries and fix branching bug ([#3531](https://github.com/tolgee/tolgee-platform/issues/3531)) ([70abc1b](https://github.com/tolgee/tolgee-platform/commit/70abc1b03588d9ad4f102b6f86f61f2002c1b283)), closes [#3527](https://github.com/tolgee/tolgee-platform/issues/3527)

## [3.167.2](https://github.com/tolgee/tolgee-platform/compare/v3.167.1...v3.167.2) (2026-03-13)


### Performance Improvements

* memoize lazy variable evaluation in PromptLazyMap ([#3514](https://github.com/tolgee/tolgee-platform/issues/3514)) ([a25ef0d](https://github.com/tolgee/tolgee-platform/commit/a25ef0dae6b0b236528a6de9e416c8c2146511f9))

## [3.167.1](https://github.com/tolgee/tolgee-platform/compare/v3.167.0...v3.167.1) (2026-03-13)


### Bug Fixes

* hide EUR column for fixed plans, format EUR to 2 decimals ([#3530](https://github.com/tolgee/tolgee-platform/issues/3530)) ([47d2181](https://github.com/tolgee/tolgee-platform/commit/47d21811e11b111b228567a5882ca69e4e3e880f))

# [3.167.0](https://github.com/tolgee/tolgee-platform/compare/v3.166.3...v3.167.0) (2026-03-12)


### Features

* map-based LLM provider config with pricing dialog ([#3492](https://github.com/tolgee/tolgee-platform/issues/3492)) ([da858c0](https://github.com/tolgee/tolgee-platform/commit/da858c03742561d22e815d50866effcef70c5ac4))

## [3.166.3](https://github.com/tolgee/tolgee-platform/compare/v3.166.2...v3.166.3) (2026-03-11)


### Bug Fixes

* prevent XXE attacks in XML-based import processors ([7c71d5a](https://github.com/tolgee/tolgee-platform/commit/7c71d5a849c9984a8c5c55b121992417442a47a5))

## [3.166.2](https://github.com/tolgee/tolgee-platform/compare/v3.166.1...v3.166.2) (2026-03-10)


### Bug Fixes

* prevent NonUniqueObjectException on duplicate screenshot references ([#3520](https://github.com/tolgee/tolgee-platform/issues/3520)) ([5fdf1f3](https://github.com/tolgee/tolgee-platform/commit/5fdf1f364132772de75bf4ebe8974b9b2a58c9de))

## [3.166.1](https://github.com/tolgee/tolgee-platform/compare/v3.166.0...v3.166.1) (2026-03-06)


### Bug Fixes

* keys trash infinite scroll + select all ([#3504](https://github.com/tolgee/tolgee-platform/issues/3504)) ([5661be2](https://github.com/tolgee/tolgee-platform/commit/5661be2b173e1a1f255955bfd5f62a109d71ada4))

# [3.166.0](https://github.com/tolgee/tolgee-platform/compare/v3.165.0...v3.166.0) (2026-03-05)


### Features

* branch creation/deletion performance improvement ([#3487](https://github.com/tolgee/tolgee-platform/issues/3487)) ([2fd41a0](https://github.com/tolgee/tolgee-platform/commit/2fd41a06c0869e3fe9f82eb06f2335f5cb459311))

# [3.165.0](https://github.com/tolgee/tolgee-platform/compare/v3.164.1...v3.165.0) (2026-03-05)


### Features

* key archiving ([#3486](https://github.com/tolgee/tolgee-platform/issues/3486)) ([ccae72e](https://github.com/tolgee/tolgee-platform/commit/ccae72e7cdf16856a0a6f4bce7a3c36b675c243b))

## [3.164.1](https://github.com/tolgee/tolgee-platform/compare/v3.164.0...v3.164.1) (2026-03-04)


### Bug Fixes

* hide branching UI elements in tasks when branching is disabled ([#3502](https://github.com/tolgee/tolgee-platform/issues/3502)) ([6a5fa0a](https://github.com/tolgee/tolgee-platform/commit/6a5fa0a620f02951842fbeb7e159430933a41afe))

# [3.164.0](https://github.com/tolgee/tolgee-platform/compare/v3.163.5...v3.164.0) (2026-03-03)


### Features

* branching SDK support ([#3499](https://github.com/tolgee/tolgee-platform/issues/3499)) ([7042f65](https://github.com/tolgee/tolgee-platform/commit/7042f6529b8819810b43e01af54d8fc35e712122))

## [3.163.5](https://github.com/tolgee/tolgee-platform/compare/v3.163.4...v3.163.5) (2026-03-01)


### Bug Fixes

* prevent LazyInitializationException in the MCP tools ([#3496](https://github.com/tolgee/tolgee-platform/issues/3496)) ([ec7d633](https://github.com/tolgee/tolgee-platform/commit/ec7d633eed1f419cc9af03a3ce7580148ab4796f))

## [3.163.4](https://github.com/tolgee/tolgee-platform/compare/v3.163.3...v3.163.4) (2026-02-28)


### Performance Improvements

* optimize batch job throughput ([#3495](https://github.com/tolgee/tolgee-platform/issues/3495)) ([09b704d](https://github.com/tolgee/tolgee-platform/commit/09b704df3d765080e496292b2665ad8d67881d66))

## [3.163.3](https://github.com/tolgee/tolgee-platform/compare/v3.163.2...v3.163.3) (2026-02-26)


### Bug Fixes

* sync MCP sessions to Redis for multi-replica deployments ([#3491](https://github.com/tolgee/tolgee-platform/issues/3491)) ([3f25d44](https://github.com/tolgee/tolgee-platform/commit/3f25d448c5790fbc83c89d9fec4ffadc4904dc81))

## [3.163.2](https://github.com/tolgee/tolgee-platform/compare/v3.163.1...v3.163.2) (2026-02-23)


### Bug Fixes

* optimize translation/key count queries for branching ([#3485](https://github.com/tolgee/tolgee-platform/issues/3485)) ([37809f6](https://github.com/tolgee/tolgee-platform/commit/37809f60021f4df2836ab954ca31f5591de835ae))

## [3.163.1](https://github.com/tolgee/tolgee-platform/compare/v3.163.0...v3.163.1) (2026-02-23)


### Bug Fixes

* restrict DELETE scope in removeDuplicityDescribingEntities ([#3478](https://github.com/tolgee/tolgee-platform/issues/3478)) ([1a2c50d](https://github.com/tolgee/tolgee-platform/commit/1a2c50db932867d1d3873ed50677f0cd661ca261))

# [3.163.0](https://github.com/tolgee/tolgee-platform/compare/v3.162.0...v3.163.0) (2026-02-20)


### Bug Fixes

* gh-982 - add tooltips ([#3417](https://github.com/tolgee/tolgee-platform/issues/3417)) ([52d5933](https://github.com/tolgee/tolgee-platform/commit/52d5933ff427570ac8883afa538a523921057c2f)), closes [#982](https://github.com/tolgee/tolgee-platform/issues/982)
* Resilient Redis cache reads for rate limiting ([#3455](https://github.com/tolgee/tolgee-platform/issues/3455)) ([a33e1d0](https://github.com/tolgee/tolgee-platform/commit/a33e1d03175b4d5a8acf1122da7cd585d1051dc8))
* sort export translations by key name (Sentry TOLGEE-BACKEND-3ED) ([#3470](https://github.com/tolgee/tolgee-platform/issues/3470)) ([320d87a](https://github.com/tolgee/tolgee-platform/commit/320d87a126d2286c7699e02ee8e03598816fe2a7)), closes [#3246](https://github.com/tolgee/tolgee-platform/issues/3246)


### Features

* rate limit translation and activity endpoints ([#3483](https://github.com/tolgee/tolgee-platform/issues/3483)) ([2f125da](https://github.com/tolgee/tolgee-platform/commit/2f125da10e5fb20747900e9c3c0979dacf44404c))

# [3.162.0](https://github.com/tolgee/tolgee-platform/compare/v3.161.0...v3.162.0) (2026-02-19)


### Features

* support billing stats API authentication ([#3468](https://github.com/tolgee/tolgee-platform/issues/3468)) ([4432f20](https://github.com/tolgee/tolgee-platform/commit/4432f20591afeaeac572d68f5764b6a0e2ebca7c))

# [3.161.0](https://github.com/tolgee/tolgee-platform/compare/v3.160.0...v3.161.0) (2026-02-19)


### Features

* add LLM provider fallback configuration ([#3477](https://github.com/tolgee/tolgee-platform/issues/3477)) ([b56ad5d](https://github.com/tolgee/tolgee-platform/commit/b56ad5db702fb7d0c740f6e307dc68c0d0c08734))
* add structured JSON output support for Anthropic provider ([#3475](https://github.com/tolgee/tolgee-platform/issues/3475)) ([64fcaec](https://github.com/tolgee/tolgee-platform/commit/64fcaecdb4b9c979937b3108dc9c6f8b72d17d88))

# [3.160.0](https://github.com/tolgee/tolgee-platform/compare/v3.159.1...v3.160.0) (2026-02-19)


### Features

* branching improvements ([#3474](https://github.com/tolgee/tolgee-platform/issues/3474)) ([255a5d0](https://github.com/tolgee/tolgee-platform/commit/255a5d06dec7054e8b913bb4ce6b97d2c7eaf0b5)), closes [#3462](https://github.com/tolgee/tolgee-platform/issues/3462) [#3469](https://github.com/tolgee/tolgee-platform/issues/3469) [#3466](https://github.com/tolgee/tolgee-platform/issues/3466)

## [3.159.1](https://github.com/tolgee/tolgee-platform/compare/v3.159.0...v3.159.1) (2026-02-18)


### Bug Fixes

* handle RateLimitBlockedException in ExceptionHandlers ([#3472](https://github.com/tolgee/tolgee-platform/issues/3472)) ([c91aaef](https://github.com/tolgee/tolgee-platform/commit/c91aaeffdb4cefce17e207be9286a846ba0cb9bb)), closes [#3451](https://github.com/tolgee/tolgee-platform/issues/3451)

# [3.159.0](https://github.com/tolgee/tolgee-platform/compare/v3.158.0...v3.159.0) (2026-02-18)


### Features

* add MCP Server integration to the integrations page ([#3473](https://github.com/tolgee/tolgee-platform/issues/3473)) ([ce0eb6d](https://github.com/tolgee/tolgee-platform/commit/ce0eb6db714043bca915663e18be3832196326b9))

# [3.158.0](https://github.com/tolgee/tolgee-platform/compare/v3.157.0...v3.158.0) (2026-02-17)


### Features

* add branching support to single-step import ([#3471](https://github.com/tolgee/tolgee-platform/issues/3471)) ([a4e87e7](https://github.com/tolgee/tolgee-platform/commit/a4e87e7bdbf59c4ebb6b6417724e4ec5d01bc966))

# [3.157.0](https://github.com/tolgee/tolgee-platform/compare/v3.156.3...v3.157.0) (2026-02-16)


### Features

* mcp server ([#3467](https://github.com/tolgee/tolgee-platform/issues/3467)) ([9ac079a](https://github.com/tolgee/tolgee-platform/commit/9ac079ae3d08d64392d3a829b6796805e5dcdede))

## [3.156.3](https://github.com/tolgee/tolgee-platform/compare/v3.156.2...v3.156.3) (2026-02-11)


### Bug Fixes

* stop doubling percent signs in Compose Multiplatform XML export ([#3465](https://github.com/tolgee/tolgee-platform/issues/3465)) ([67d2e29](https://github.com/tolgee/tolgee-platform/commit/67d2e299155b9991a242ad7a3ce7bb6ea8f1ab26)), closes [#3368](https://github.com/tolgee/tolgee-platform/issues/3368)

## [3.156.2](https://github.com/tolgee/tolgee-platform/compare/v3.156.1...v3.156.2) (2026-02-09)


### Bug Fixes

* use project base language for xcstrings sourceLanguage field ([#3446](https://github.com/tolgee/tolgee-platform/issues/3446)) ([b0a050e](https://github.com/tolgee/tolgee-platform/commit/b0a050eacfdc1d54587dcb2adcac916983626316))

## [3.156.1](https://github.com/tolgee/tolgee-platform/compare/v3.156.0...v3.156.1) (2026-02-08)


### Bug Fixes

* stop escaping percent signs in Compose Multiplatform XML export ([#3457](https://github.com/tolgee/tolgee-platform/issues/3457)) ([86d4a1a](https://github.com/tolgee/tolgee-platform/commit/86d4a1a5159abf94d239198a890c6e1bf732bea5)), closes [#3368](https://github.com/tolgee/tolgee-platform/issues/3368)

# [3.156.0](https://github.com/tolgee/tolgee-platform/compare/v3.155.0...v3.156.0) (2026-02-06)


### Features

* branching ([#3246](https://github.com/tolgee/tolgee-platform/issues/3246)) ([528a17e](https://github.com/tolgee/tolgee-platform/commit/528a17e4279bc764d8b7574f896dfc47a013f62e))

# [3.155.0](https://github.com/tolgee/tolgee-platform/compare/v3.154.0...v3.155.0) (2026-02-05)


### Features

* Add version-aware cache clearing mechanism ([#3452](https://github.com/tolgee/tolgee-platform/issues/3452)) ([7808583](https://github.com/tolgee/tolgee-platform/commit/7808583b1e73ea95e6764e492858947ba86115e7))

# [3.154.0](https://github.com/tolgee/tolgee-platform/compare/v3.153.0...v3.154.0) (2026-02-05)


### Features

* Strike-based connection dropping for rate limit bandwidth reduction ([#3451](https://github.com/tolgee/tolgee-platform/issues/3451)) ([68b5250](https://github.com/tolgee/tolgee-platform/commit/68b5250832eabe372f00e6f397f7fa38bf67e1f7))

# [3.153.0](https://github.com/tolgee/tolgee-platform/compare/v3.152.4...v3.153.0) (2026-02-05)


### Features

* Add batch job performance monitoring ([#3450](https://github.com/tolgee/tolgee-platform/issues/3450)) ([cc2dc7e](https://github.com/tolgee/tolgee-platform/commit/cc2dc7e4a1ce8cbd9492162c85c55310fb001c1b))

## [3.152.4](https://github.com/tolgee/tolgee-platform/compare/v3.152.3...v3.152.4) (2026-02-02)


### Bug Fixes

* aggregate stack traces for MultipleItemsFailedException ([#3444](https://github.com/tolgee/tolgee-platform/issues/3444)) ([4b54c5f](https://github.com/tolgee/tolgee-platform/commit/4b54c5f2de8bd0af75dcc0968357cabcfaf6a03e))

## [3.152.3](https://github.com/tolgee/tolgee-platform/compare/v3.152.2...v3.152.3) (2026-02-02)


### Bug Fixes

* Fix stars icon size ([#3443](https://github.com/tolgee/tolgee-platform/issues/3443)) ([e18707f](https://github.com/tolgee/tolgee-platform/commit/e18707fcbdb7f761d4a8d6f9e99b40fa6183b999))

## [3.152.2](https://github.com/tolgee/tolgee-platform/compare/v3.152.1...v3.152.2) (2026-01-30)


### Bug Fixes

* properly format plural C-like placeholders ([#3441](https://github.com/tolgee/tolgee-platform/issues/3441)) ([64d3da8](https://github.com/tolgee/tolgee-platform/commit/64d3da86ef88617f3939e8c0c1a5695836183ad4)), closes [#3409](https://github.com/tolgee/tolgee-platform/issues/3409)

## [3.152.1](https://github.com/tolgee/tolgee-platform/compare/v3.152.0...v3.152.1) (2026-01-30)


### Bug Fixes

* add validCheckSum for modified index changesets ([#3440](https://github.com/tolgee/tolgee-platform/issues/3440)) ([f595943](https://github.com/tolgee/tolgee-platform/commit/f59594385fdb5c6f4ec9a204744a28c176eed06c)), closes [#3436](https://github.com/tolgee/tolgee-platform/issues/3436) [#3439](https://github.com/tolgee/tolgee-platform/issues/3439)

# [3.152.0](https://github.com/tolgee/tolgee-platform/compare/v3.151.1...v3.152.0) (2026-01-30)


### Features

* add zip output support for CDN ([#3432](https://github.com/tolgee/tolgee-platform/issues/3432)) ([d31df7e](https://github.com/tolgee/tolgee-platform/commit/d31df7e9cd1dd7cbfce8f8b1b43378c1af1516a5))

## [3.151.1](https://github.com/tolgee/tolgee-platform/compare/v3.151.0...v3.151.1) (2026-01-29)


### Bug Fixes

* use CREATE INDEX CONCURRENTLY for large table migrations ([#3436](https://github.com/tolgee/tolgee-platform/issues/3436)) ([39b2913](https://github.com/tolgee/tolgee-platform/commit/39b2913efdf7afb245d84c4814f72bfaafc8541e))

# [3.151.0](https://github.com/tolgee/tolgee-platform/compare/v3.150.3...v3.151.0) (2026-01-29)


### Bug Fixes

* publish events for organization level activity ([#3435](https://github.com/tolgee/tolgee-platform/issues/3435)) ([1eaca46](https://github.com/tolgee/tolgee-platform/commit/1eaca4610b16d9c81e12009de4052af1eaeeccac)), closes [#3377](https://github.com/tolgee/tolgee-platform/issues/3377)
* publish glossary export as business event + use enriched event for generating key for publishOnceInTime cache ([#3433](https://github.com/tolgee/tolgee-platform/issues/3433)) ([61b2954](https://github.com/tolgee/tolgee-platform/commit/61b295446097ff2667f4cc39bba7cfaa42c6df3a))


### Features

* add indexes on activity_revision and batch_job timestamps ([#3431](https://github.com/tolgee/tolgee-platform/issues/3431)) ([8b3f14b](https://github.com/tolgee/tolgee-platform/commit/8b3f14b691bba7b807f1345dd6ed79cb10cd3e53))

## [3.150.3](https://github.com/tolgee/tolgee-platform/compare/v3.150.2...v3.150.3) (2026-01-29)


### Bug Fixes

* implement round-robin scheduling for batch job chunks ([#3428](https://github.com/tolgee/tolgee-platform/issues/3428)) ([d4043bf](https://github.com/tolgee/tolgee-platform/commit/d4043bf4bf4d5cc14b06436ef69619208df808d2))
* increase default export rate limit ([#3419](https://github.com/tolgee/tolgee-platform/issues/3419)) ([d07f849](https://github.com/tolgee/tolgee-platform/commit/d07f8494e2e10e6904ac10b312a810cbf6e74f87))

## [3.150.2](https://github.com/tolgee/tolgee-platform/compare/v3.150.1...v3.150.2) (2026-01-29)


### Bug Fixes

* inconsistent property names vs prefixes ([#3429](https://github.com/tolgee/tolgee-platform/issues/3429)) ([2551645](https://github.com/tolgee/tolgee-platform/commit/2551645d063829a4a4bffb498be06802d2e9701c))

## [3.150.1](https://github.com/tolgee/tolgee-platform/compare/v3.150.0...v3.150.1) (2026-01-28)


### Bug Fixes

* dont count requests which result in "304 Not Modified" towards export rate limit ([#3420](https://github.com/tolgee/tolgee-platform/issues/3420)) ([6703b47](https://github.com/tolgee/tolgee-platform/commit/6703b47b137e78ca8140d4b235dd0184d3b5885c))

# [3.150.0](https://github.com/tolgee/tolgee-platform/compare/v3.149.1...v3.150.0) (2026-01-27)


### Features

* glossary improvements ([#3381](https://github.com/tolgee/tolgee-platform/issues/3381)) ([2308d90](https://github.com/tolgee/tolgee-platform/commit/2308d90991dd591cc4bddb69e52f6586e8a400bd)), closes [#3320](https://github.com/tolgee/tolgee-platform/issues/3320)

## [3.149.1](https://github.com/tolgee/tolgee-platform/compare/v3.149.0...v3.149.1) (2026-01-27)


### Bug Fixes

* add translation suggestions scope to Edit role ([#3385](https://github.com/tolgee/tolgee-platform/issues/3385)) ([3516865](https://github.com/tolgee/tolgee-platform/commit/3516865fb3c0122c077598ca4669364a30f62b58)), closes [#3386](https://github.com/tolgee/tolgee-platform/issues/3386)
* use Authorization header for DeepL API requests ([#3416](https://github.com/tolgee/tolgee-platform/issues/3416)) ([619f118](https://github.com/tolgee/tolgee-platform/commit/619f1188cc55d1219187d65ceb0906d5947ec3b8)), closes [#3400](https://github.com/tolgee/tolgee-platform/issues/3400)

# [3.149.0](https://github.com/tolgee/tolgee-platform/compare/v3.148.0...v3.149.0) (2026-01-23)


### Bug Fixes

* hotfix otel version docker argument in github workflows ([e07fb39](https://github.com/tolgee/tolgee-platform/commit/e07fb393e4865cab817473a2335ece44385793cd))


### Features

* Add OpenTelemetry instrumentation, local tracing infrastructure and tutorial ([#3406](https://github.com/tolgee/tolgee-platform/issues/3406)) ([14cfbe6](https://github.com/tolgee/tolgee-platform/commit/14cfbe6054cde92851f9a6032373a851fc0aa41f))

# [3.148.0](https://github.com/tolgee/tolgee-platform/compare/v3.147.5...v3.148.0) (2026-01-23)


### Features

* add real-time action feedback for batch operations ([#3405](https://github.com/tolgee/tolgee-platform/issues/3405)) ([0d99489](https://github.com/tolgee/tolgee-platform/commit/0d99489ddc2a046c6211ffae260684c0b81760a4))

## [3.147.5](https://github.com/tolgee/tolgee-platform/compare/v3.147.4...v3.147.5) (2026-01-23)


### Bug Fixes

* use subquery for batch job cleanup to avoid parameter limit ([#3407](https://github.com/tolgee/tolgee-platform/issues/3407)) ([76f63c3](https://github.com/tolgee/tolgee-platform/commit/76f63c3b306755436172b6bce37869bdd84bb236))

## [3.147.4](https://github.com/tolgee/tolgee-platform/compare/v3.147.3...v3.147.4) (2026-01-23)


### Bug Fixes

* optimize batch job state management ([#3392](https://github.com/tolgee/tolgee-platform/issues/3392)) ([9f47a14](https://github.com/tolgee/tolgee-platform/commit/9f47a14f3541088c5e0eee8b95426bbd61325f29))

## [3.147.3](https://github.com/tolgee/tolgee-platform/compare/v3.147.2...v3.147.3) (2026-01-22)


### Bug Fixes

* add scheduled job for cleaning old batch jobs ([#3401](https://github.com/tolgee/tolgee-platform/issues/3401)) ([8384258](https://github.com/tolgee/tolgee-platform/commit/8384258aba5a1e769805da5a85cf73ab8d753f08))

## [3.147.2](https://github.com/tolgee/tolgee-platform/compare/v3.147.1...v3.147.2) (2026-01-21)


### Bug Fixes

* Handle rate-limiting exceptions consistently in LLM provider service ([#3370](https://github.com/tolgee/tolgee-platform/issues/3370)) ([5b66a9e](https://github.com/tolgee/tolgee-platform/commit/5b66a9ee3455b950eab1e7c7ce5b9a8f1a247ebf))
* update LlmRateLimitedException to use retry time ([#3399](https://github.com/tolgee/tolgee-platform/issues/3399)) ([446f3a1](https://github.com/tolgee/tolgee-platform/commit/446f3a187fd6a91f1ac3b28c3966f7ee74b17982))

## [3.147.1](https://github.com/tolgee/tolgee-platform/compare/v3.147.0...v3.147.1) (2026-01-19)


### Bug Fixes

* count per-job executions for maxPerJobConcurrency check ([#3394](https://github.com/tolgee/tolgee-platform/issues/3394)) ([ea4064a](https://github.com/tolgee/tolgee-platform/commit/ea4064ad2b072830c91b5b6491d92e09047dc581))
* prevent lock loss in SimpleLockingProvider ([#3393](https://github.com/tolgee/tolgee-platform/issues/3393)) ([bcd5629](https://github.com/tolgee/tolgee-platform/commit/bcd562983fe7d9c2379d2d6925c2d98712bef4d6))

# [3.147.0](https://github.com/tolgee/tolgee-platform/compare/v3.146.2...v3.147.0) (2026-01-19)


### Features

* gh-3379 introduce aggregate exception handling for items in chunk ([#3382](https://github.com/tolgee/tolgee-platform/issues/3382)) ([8ff87c6](https://github.com/tolgee/tolgee-platform/commit/8ff87c604b999abd88f8694037a7dfa292153016)), closes [#3379](https://github.com/tolgee/tolgee-platform/issues/3379)

## [3.146.2](https://github.com/tolgee/tolgee-platform/compare/v3.146.1...v3.146.2) (2026-01-16)


### Bug Fixes

* optimize tagging memory ([#3380](https://github.com/tolgee/tolgee-platform/issues/3380)) ([fa86c57](https://github.com/tolgee/tolgee-platform/commit/fa86c574537325b752cdbd61e65ff5798a2ee98a))

## [3.146.1](https://github.com/tolgee/tolgee-platform/compare/v3.146.0...v3.146.1) (2026-01-09)


### Bug Fixes

* don't rate limit export endpoint twice ([#3371](https://github.com/tolgee/tolgee-platform/issues/3371)) ([5cf2454](https://github.com/tolgee/tolgee-platform/commit/5cf24546f4d2e724b9c34a64c473145ca4bd13b9))
* use correct languageInfo when validating Mt settings ([#3357](https://github.com/tolgee/tolgee-platform/issues/3357)) ([599ad9c](https://github.com/tolgee/tolgee-platform/commit/599ad9cd96d8ca88e68a23859fd0c30bf2d583ec)), closes [#3353](https://github.com/tolgee/tolgee-platform/issues/3353)

# [3.146.0](https://github.com/tolgee/tolgee-platform/compare/v3.145.5...v3.146.0) (2026-01-09)


### Features

* add manifest in generated files by exporter for Android SDK ([#3352](https://github.com/tolgee/tolgee-platform/issues/3352)) ([e2d9699](https://github.com/tolgee/tolgee-platform/commit/e2d969922c81d3fc40b713fc65aefaaa22e2ff6d))

## [3.145.5](https://github.com/tolgee/tolgee-platform/compare/v3.145.4...v3.145.5) (2026-01-07)


### Bug Fixes

* Respect configurable concurrency for auto-translation jobs ([#3367](https://github.com/tolgee/tolgee-platform/issues/3367)) ([66ac1fd](https://github.com/tolgee/tolgee-platform/commit/66ac1fdf0b18b61ef5e9b62f4407baa87b14ca89))

## [3.145.4](https://github.com/tolgee/tolgee-platform/compare/v3.145.3...v3.145.4) (2026-01-05)


### Bug Fixes

* Rate limit export & trace log time ([#3364](https://github.com/tolgee/tolgee-platform/issues/3364)) ([90830dd](https://github.com/tolgee/tolgee-platform/commit/90830ddf71804d9d1c2f8e65a26f4041a5447d1e))
* Trace logging content delivery serialization ([#3365](https://github.com/tolgee/tolgee-platform/issues/3365)) ([5c6400b](https://github.com/tolgee/tolgee-platform/commit/5c6400bae95d1299927c1cea28837f0f0b9c135e))

## [3.145.3](https://github.com/tolgee/tolgee-platform/compare/v3.145.2...v3.145.3) (2026-01-05)


### Bug Fixes

* update status of pending chunks in redis/local queue ([#3355](https://github.com/tolgee/tolgee-platform/issues/3355)) ([959fda0](https://github.com/tolgee/tolgee-platform/commit/959fda07300a471fc54726d52b8485fa85884d22))

## [3.145.2](https://github.com/tolgee/tolgee-platform/compare/v3.145.1...v3.145.2) (2025-12-22)


### Bug Fixes

* billing admin > plan popularity storing bugs ([#3360](https://github.com/tolgee/tolgee-platform/issues/3360)) ([2eef402](https://github.com/tolgee/tolgee-platform/commit/2eef4028a1a61c198cab2f3eea60c833edbfab05))

## [3.145.1](https://github.com/tolgee/tolgee-platform/compare/v3.145.0...v3.145.1) (2025-12-22)


### Bug Fixes

* Export -> escape newlines in Apple .strings files ([#3358](https://github.com/tolgee/tolgee-platform/issues/3358)) ([38f8c12](https://github.com/tolgee/tolgee-platform/commit/38f8c12a22c0971d3e0c1aa092a1205e69e78a89)), closes [#3322](https://github.com/tolgee/tolgee-platform/issues/3322)

# [3.145.0](https://github.com/tolgee/tolgee-platform/compare/v3.144.1...v3.145.0) (2025-12-21)


### Bug Fixes

* User preferences storage & admin: sorted billing plans by popularity ([#3266](https://github.com/tolgee/tolgee-platform/issues/3266)) ([9203d59](https://github.com/tolgee/tolgee-platform/commit/9203d592c2700db582e943b435f8e87fd8776223))


### Features

* close search field on escape key ([#3354](https://github.com/tolgee/tolgee-platform/issues/3354)) ([fa675aa](https://github.com/tolgee/tolgee-platform/commit/fa675aadca14d710853d94f8ffc2354d5af2e032))

## [3.144.1](https://github.com/tolgee/tolgee-platform/compare/v3.144.0...v3.144.1) (2025-12-19)


### Bug Fixes

* Fix plural form syntax to confirm to gettext ([#3346](https://github.com/tolgee/tolgee-platform/issues/3346)) ([c84dab6](https://github.com/tolgee/tolgee-platform/commit/c84dab60a54e83a07189d4f6f21f71e5d8302675)), closes [/github.com/autotools-mirror/gettext/blob/abb256e01e99223e98f172aaf0bb963ccdb17bee/gettext-runtime/intl/plural.y#L271](https://github.com//github.com/autotools-mirror/gettext/blob/abb256e01e99223e98f172aaf0bb963ccdb17bee/gettext-runtime/intl/plural.y/issues/L271)

# [3.144.0](https://github.com/tolgee/tolgee-platform/compare/v3.143.0...v3.144.0) (2025-12-18)


### Features

* allow webp upload for project/profile avatars ([#3340](https://github.com/tolgee/tolgee-platform/issues/3340)) ([abc8431](https://github.com/tolgee/tolgee-platform/commit/abc8431b5721d900f746443505cb275b33827b44))

# [3.143.0](https://github.com/tolgee/tolgee-platform/compare/v3.142.0...v3.143.0) (2025-12-15)


### Features

* Allow websocket PAK/PAT auth, caching, eTag for export ([#3203](https://github.com/tolgee/tolgee-platform/issues/3203)) ([56523df](https://github.com/tolgee/tolgee-platform/commit/56523df9b6df652bdcc1541ffbde68f87abeb0fb))

# [3.142.0](https://github.com/tolgee/tolgee-platform/compare/v3.141.2...v3.142.0) (2025-12-10)


### Features

* Store data for LLM Analytics, Diagnostics, Fixed LLM errors ([#3328](https://github.com/tolgee/tolgee-platform/issues/3328)) ([88ecdb1](https://github.com/tolgee/tolgee-platform/commit/88ecdb19bd5c018ed6137be8b4680d5ff6d604db))

## [3.141.2](https://github.com/tolgee/tolgee-platform/compare/v3.141.1...v3.141.2) (2025-12-03)


### Bug Fixes

* add back color dots next to the translation state filters ([#3324](https://github.com/tolgee/tolgee-platform/issues/3324)) ([6555495](https://github.com/tolgee/tolgee-platform/commit/6555495f39789ff474f561bf1bfc4a885c57ccbd))

## [3.141.1](https://github.com/tolgee/tolgee-platform/compare/v3.141.0...v3.141.1) (2025-11-22)


### Bug Fixes

* show a welcome message in the web console ([#3319](https://github.com/tolgee/tolgee-platform/issues/3319)) ([eae8737](https://github.com/tolgee/tolgee-platform/commit/eae873709c5d290efaf3f2c9de6f452648fb642f))

# [3.141.0](https://github.com/tolgee/tolgee-platform/compare/v3.140.4...v3.141.0) (2025-11-19)


### Bug Fixes

* handle numbered placeholders when exporting Apple Stringsdict plurals ([#3314](https://github.com/tolgee/tolgee-platform/issues/3314)) ([881486b](https://github.com/tolgee/tolgee-platform/commit/881486b0550f4f820668e62fa1542b355088d5fc))


### Features

* Add intercom support ([#3315](https://github.com/tolgee/tolgee-platform/issues/3315)) ([5a4d668](https://github.com/tolgee/tolgee-platform/commit/5a4d668dcfeb7f79086a3ee3ac3c0f570774e1f3))

## [3.140.4](https://github.com/tolgee/tolgee-platform/compare/v3.140.3...v3.140.4) (2025-11-14)


### Bug Fixes

* Revert "fix: send temperature as 0 for OpenaiApi LLM providers ([#3308](https://github.com/tolgee/tolgee-platform/issues/3308))" ([#3312](https://github.com/tolgee/tolgee-platform/issues/3312)) ([9010a61](https://github.com/tolgee/tolgee-platform/commit/9010a61be18655340f27dc9ffd53bc2f18236e5b))

## [3.140.3](https://github.com/tolgee/tolgee-platform/compare/v3.140.2...v3.140.3) (2025-11-13)


### Bug Fixes

* increase length limit for llm provider url and api key ([#3310](https://github.com/tolgee/tolgee-platform/issues/3310)) ([1a475a9](https://github.com/tolgee/tolgee-platform/commit/1a475a97ec6ed53bac90b9a9c815ae2ede53b5f1)), closes [#3295](https://github.com/tolgee/tolgee-platform/issues/3295)

## [3.140.2](https://github.com/tolgee/tolgee-platform/compare/v3.140.1...v3.140.2) (2025-11-13)


### Bug Fixes

* limit length of activity changes for diffing ([#3309](https://github.com/tolgee/tolgee-platform/issues/3309)) ([659d8c8](https://github.com/tolgee/tolgee-platform/commit/659d8c8d5efbacc14a80949b5814d479489a5de7)), closes [#3298](https://github.com/tolgee/tolgee-platform/issues/3298)

## [3.140.1](https://github.com/tolgee/tolgee-platform/compare/v3.140.0...v3.140.1) (2025-11-13)


### Bug Fixes

* send temperature as 0 for OpenaiApi LLM providers ([#3308](https://github.com/tolgee/tolgee-platform/issues/3308)) ([762621d](https://github.com/tolgee/tolgee-platform/commit/762621d4321f16bafdd088f765eb180d0bf0880f)), closes [#3297](https://github.com/tolgee/tolgee-platform/issues/3297)

# [3.140.0](https://github.com/tolgee/tolgee-platform/compare/v3.139.0...v3.140.0) (2025-11-12)


### Features

* Event grouping in PostHog ([#3302](https://github.com/tolgee/tolgee-platform/issues/3302)) ([4a1987c](https://github.com/tolgee/tolgee-platform/commit/4a1987cd24879b9200d7ea26437307cd8d99fe36))

# [3.139.0](https://github.com/tolgee/tolgee-platform/compare/v3.138.2...v3.139.0) (2025-11-12)


### Features

* add subscription and org details to Chatwoot support widget ([#3277](https://github.com/tolgee/tolgee-platform/issues/3277)) ([ea8b018](https://github.com/tolgee/tolgee-platform/commit/ea8b018bcb68b6a63d345c33c9baffaac47d459e))

## [3.138.2](https://github.com/tolgee/tolgee-platform/compare/v3.138.1...v3.138.2) (2025-11-07)


### Bug Fixes

* update glossary documentation links and temporarily hide import section ([#3278](https://github.com/tolgee/tolgee-platform/issues/3278)) ([1bcaf4e](https://github.com/tolgee/tolgee-platform/commit/1bcaf4e630485b162a18b57d20c55fe647867d61))

## [3.138.1](https://github.com/tolgee/tolgee-platform/compare/v3.138.0...v3.138.1) (2025-11-06)


### Bug Fixes

* make extension placeholder for fileStructureTemplate optional ([#3299](https://github.com/tolgee/tolgee-platform/issues/3299)) ([04b5f83](https://github.com/tolgee/tolgee-platform/commit/04b5f8330037472f3113eb10881d6b17153102d3)), closes [#3291](https://github.com/tolgee/tolgee-platform/issues/3291)

# [3.138.0](https://github.com/tolgee/tolgee-platform/compare/v3.137.2...v3.138.0) (2025-11-04)


### Features

* glossary import and export ([#3268](https://github.com/tolgee/tolgee-platform/issues/3268)) ([70ac9e6](https://github.com/tolgee/tolgee-platform/commit/70ac9e6296a3dafdb741d6ce21cd1d2457c56713)), closes [#3103](https://github.com/tolgee/tolgee-platform/issues/3103)

## [3.137.2](https://github.com/tolgee/tolgee-platform/compare/v3.137.1...v3.137.2) (2025-11-03)


### Bug Fixes

* missing error translation when third party provider doesn't send over user e-mail ([#3293](https://github.com/tolgee/tolgee-platform/issues/3293)) ([202f440](https://github.com/tolgee/tolgee-platform/commit/202f440ed55837d47f7d340caa7871a1dedeff2f))

## [3.137.1](https://github.com/tolgee/tolgee-platform/compare/v3.137.0...v3.137.1) (2025-10-30)


### Bug Fixes

* Optimize batch queue population ([#3287](https://github.com/tolgee/tolgee-platform/issues/3287)) ([05bff5e](https://github.com/tolgee/tolgee-platform/commit/05bff5e24329961255507481e12ca841d42f5741))

# [3.137.0](https://github.com/tolgee/tolgee-platform/compare/v3.136.1...v3.137.0) (2025-10-27)


### Features

* display language option for Chinese on the UI ([#3249](https://github.com/tolgee/tolgee-platform/issues/3249)) ([9756b8c](https://github.com/tolgee/tolgee-platform/commit/9756b8cae2952f11d66a0070985089044af1b6a7))

## [3.136.1](https://github.com/tolgee/tolgee-platform/compare/v3.136.0...v3.136.1) (2025-10-19)


### Bug Fixes

* Plural collisions in structured formats ([#3280](https://github.com/tolgee/tolgee-platform/issues/3280)) ([b2b6f16](https://github.com/tolgee/tolgee-platform/commit/b2b6f16e197b55127e3751a6d4dd7c188afac0cd))

# [3.136.0](https://github.com/tolgee/tolgee-platform/compare/v3.135.0...v3.136.0) (2025-10-17)


### Features

* supporter user role ([#3248](https://github.com/tolgee/tolgee-platform/issues/3248)) ([d031bff](https://github.com/tolgee/tolgee-platform/commit/d031bff0b8ed9511ce330ab42be0e8fd982da405)), closes [#3218](https://github.com/tolgee/tolgee-platform/issues/3218)

# [3.135.0](https://github.com/tolgee/tolgee-platform/compare/v3.134.0...v3.135.0) (2025-10-15)


### Features

* update openapi-typescript from v4.0.2 to v5.4.2 ([#3264](https://github.com/tolgee/tolgee-platform/issues/3264)) ([c68b109](https://github.com/tolgee/tolgee-platform/commit/c68b109158a9fc818281e4a1f729ee7d241bfe6e))

# [3.134.0](https://github.com/tolgee/tolgee-platform/compare/v3.133.3...v3.134.0) (2025-10-15)


### Features

* Added indication to accounts without 2FA ([#3274](https://github.com/tolgee/tolgee-platform/issues/3274)) ([0723e59](https://github.com/tolgee/tolgee-platform/commit/0723e5924fd1bb1e39712b74d998819914c5b5d2))

## [3.133.3](https://github.com/tolgee/tolgee-platform/compare/v3.133.2...v3.133.3) (2025-10-10)


### Bug Fixes

* batch job processing ([#3265](https://github.com/tolgee/tolgee-platform/issues/3265)) ([24d2f0c](https://github.com/tolgee/tolgee-platform/commit/24d2f0c49fc4c0024e4d9c8bfb8525426195c1a5))

## [3.133.2](https://github.com/tolgee/tolgee-platform/compare/v3.133.1...v3.133.2) (2025-10-10)


### Bug Fixes

* allow disabling accounts of managed users when user cannot be removed - allows owners of organizations with sso to remove users ([#3263](https://github.com/tolgee/tolgee-platform/issues/3263)) ([fa0a37f](https://github.com/tolgee/tolgee-platform/commit/fa0a37f2571568cbaf4a29c7783567bbd181d56b))

## [3.133.1](https://github.com/tolgee/tolgee-platform/compare/v3.133.0...v3.133.1) (2025-10-03)


### Bug Fixes

* TranslationSuggestionControllerStreamingTest - spring bug on async processing (ignore test, when it happens) ([#3261](https://github.com/tolgee/tolgee-platform/issues/3261)) ([642aa61](https://github.com/tolgee/tolgee-platform/commit/642aa613e2176e7781f5326c986e76900182d721))

# [3.133.0](https://github.com/tolgee/tolgee-platform/compare/v3.132.4...v3.133.0) (2025-10-01)


### Features

* Copy base text icon in translation edit mode changed ([#3258](https://github.com/tolgee/tolgee-platform/issues/3258)) ([0c24f25](https://github.com/tolgee/tolgee-platform/commit/0c24f25238a6e58650ca8808777ff8dd04325674)), closes [#3255](https://github.com/tolgee/tolgee-platform/issues/3255)

## [3.132.4](https://github.com/tolgee/tolgee-platform/compare/v3.132.3...v3.132.4) (2025-09-24)


### Bug Fixes

* get back accidently removed billing methods from jpa repos ([#3250](https://github.com/tolgee/tolgee-platform/issues/3250)) ([5a8a6d2](https://github.com/tolgee/tolgee-platform/commit/5a8a6d2c83f95618dbc95f59b6b3266e2a9665a5))
* prevent duplicate Sentry initialization in MandatoryDataProvider ([#3251](https://github.com/tolgee/tolgee-platform/issues/3251)) ([c764f11](https://github.com/tolgee/tolgee-platform/commit/c764f11271ad85aa69c8bb74cf21bb2e19f0cb14))

## [3.132.3](https://github.com/tolgee/tolgee-platform/compare/v3.132.2...v3.132.3) (2025-09-17)


### Bug Fixes

* ConcurrentModificationException in V2ExportAllFormatsTest ([#3233](https://github.com/tolgee/tolgee-platform/issues/3233)) ([8f40eed](https://github.com/tolgee/tolgee-platform/commit/8f40eedcded92627d5af22b81e4a2754fce32798)), closes [/github.com/spring-projects/spring-security/issues/11452#issuecomment-1172491187](https://github.com//github.com/spring-projects/spring-security/issues/11452/issues/issuecomment-1172491187)

## [3.132.2](https://github.com/tolgee/tolgee-platform/compare/v3.132.1...v3.132.2) (2025-09-11)


### Bug Fixes

* add top banner announcement - improved figma plugin and released android and ios sdks ([#3244](https://github.com/tolgee/tolgee-platform/issues/3244)) ([9e20c3d](https://github.com/tolgee/tolgee-platform/commit/9e20c3d87a042491b9b2d454a733084eb16eae2e))

## [3.132.1](https://github.com/tolgee/tolgee-platform/compare/v3.132.0...v3.132.1) (2025-09-09)


### Bug Fixes

* add support for lists in plaform docs + fixes for rendering existing config ([#3231](https://github.com/tolgee/tolgee-platform/issues/3231)) ([4c1eaf9](https://github.com/tolgee/tolgee-platform/commit/4c1eaf9ed7e7571b7a21461eb7fdeb538ce16b3d))
* suggestion fixes ([#3208](https://github.com/tolgee/tolgee-platform/issues/3208)) ([c61bf46](https://github.com/tolgee/tolgee-platform/commit/c61bf467fe79826440cce9d40d08f86591458f50))

# [3.132.0](https://github.com/tolgee/tolgee-platform/compare/v3.131.0...v3.132.0) (2025-09-01)


### Bug Fixes

* handle reading invalid zip files properly ([#3220](https://github.com/tolgee/tolgee-platform/issues/3220)) ([1ef36e5](https://github.com/tolgee/tolgee-platform/commit/1ef36e508acbdd4d0df2d5dd8d4b150ce6015c4d))


### Features

* show MFA badges in the lists of users ([#3228](https://github.com/tolgee/tolgee-platform/issues/3228)) ([2e11291](https://github.com/tolgee/tolgee-platform/commit/2e11291fd5a84c16ba016d02e733e2ad3713e88c)), closes [#3222](https://github.com/tolgee/tolgee-platform/issues/3222)

# [3.131.0](https://github.com/tolgee/tolgee-platform/compare/v3.130.1...v3.131.0) (2025-08-28)


### Features

* Add ability to select All or None languages for batch operations ([#3221](https://github.com/tolgee/tolgee-platform/issues/3221)) ([28b2aa6](https://github.com/tolgee/tolgee-platform/commit/28b2aa6c7e01d82ed8aec740c56a50ec779bbc1f))

## [3.130.1](https://github.com/tolgee/tolgee-platform/compare/v3.130.0...v3.130.1) (2025-08-27)


### Bug Fixes

* avoid constraint violation from marking transaction rollback-only - fixes flaky SeatCountLimitTest ([#3225](https://github.com/tolgee/tolgee-platform/issues/3225)) ([eef1106](https://github.com/tolgee/tolgee-platform/commit/eef1106a569a42628076110e6ecd2ec18aa30d65))
* fallback to key if PO_FILE_MSG_ID_PLURAL_CUSTOM_KEY unavailable ([#3224](https://github.com/tolgee/tolgee-platform/issues/3224)) ([2ce8fa9](https://github.com/tolgee/tolgee-platform/commit/2ce8fa9efd29b82a084d327892d3092622e47541)), closes [#3011](https://github.com/tolgee/tolgee-platform/issues/3011)
* remove spaces around equals in plurals rules for PO exports ([#3223](https://github.com/tolgee/tolgee-platform/issues/3223)) ([1f33ecc](https://github.com/tolgee/tolgee-platform/commit/1f33ecc7387e8e18aa78f636437a26331a183849)), closes [#3011](https://github.com/tolgee/tolgee-platform/issues/3011)

# [3.130.0](https://github.com/tolgee/tolgee-platform/compare/v3.129.0...v3.130.0) (2025-08-25)


### Features

* add export formats Apple SDK and Android SDK + integration steps for Android SDK ([#3186](https://github.com/tolgee/tolgee-platform/issues/3186)) ([775b4e2](https://github.com/tolgee/tolgee-platform/commit/775b4e2d596959c9f5881b7642bf352f36e126a9))

# [3.129.0](https://github.com/tolgee/tolgee-platform/compare/v3.128.1...v3.129.0) (2025-08-25)


### Features

* subscription name consistency ([#3155](https://github.com/tolgee/tolgee-platform/issues/3155)) ([6848a44](https://github.com/tolgee/tolgee-platform/commit/6848a44ae00c95611e4365c036d3add2ae42a149))

## [3.128.1](https://github.com/tolgee/tolgee-platform/compare/v3.128.0...v3.128.1) (2025-08-25)


### Bug Fixes

* handle MediaTypeNotSupported properly ([#3219](https://github.com/tolgee/tolgee-platform/issues/3219)) ([169fec1](https://github.com/tolgee/tolgee-platform/commit/169fec1173226fd016c89a16a5d18a42c43aa82a))

# [3.128.0](https://github.com/tolgee/tolgee-platform/compare/v3.127.5...v3.128.0) (2025-08-22)


### Features

* administration plans UI improvements ([#3152](https://github.com/tolgee/tolgee-platform/issues/3152)) ([34608ee](https://github.com/tolgee/tolgee-platform/commit/34608eeedaff52d387d8e3c6ff3005c8ddfc7059))

## [3.127.5](https://github.com/tolgee/tolgee-platform/compare/v3.127.4...v3.127.5) (2025-08-22)


### Bug Fixes

* api schemas after dependencies update ([#3212](https://github.com/tolgee/tolgee-platform/issues/3212)) ([ac1842b](https://github.com/tolgee/tolgee-platform/commit/ac1842b296db71aa350048eec6044677f719d364))

## [3.127.4](https://github.com/tolgee/tolgee-platform/compare/v3.127.3...v3.127.4) (2025-08-21)


### Bug Fixes

* change base for UnsupportedXliffVersionException to avoid 500 ([#3199](https://github.com/tolgee/tolgee-platform/issues/3199)) ([af41cc2](https://github.com/tolgee/tolgee-platform/commit/af41cc2b7dc7ee49f2878702d691439c67d9bbe0))
* increase max part count - allow uploading more files in single request ([#3214](https://github.com/tolgee/tolgee-platform/issues/3214)) ([091b809](https://github.com/tolgee/tolgee-platform/commit/091b8090b131f79ed12e8cf1d11b3e79780fd5b0))

## [3.127.3](https://github.com/tolgee/tolgee-platform/compare/v3.127.2...v3.127.3) (2025-08-15)


### Bug Fixes

* Update dependencies ([#3204](https://github.com/tolgee/tolgee-platform/issues/3204)) ([f939f72](https://github.com/tolgee/tolgee-platform/commit/f939f72f38b4cae2a88e4d0ea46fb8380b495195))

## [3.127.2](https://github.com/tolgee/tolgee-platform/compare/v3.127.1...v3.127.2) (2025-08-14)


### Bug Fixes

* Cannot export to several formats using UI when a project contain… ([#3205](https://github.com/tolgee/tolgee-platform/issues/3205)) ([5804c48](https://github.com/tolgee/tolgee-platform/commit/5804c48105a03954f4a8403f883241b3cb6bc2c2))

## [3.127.1](https://github.com/tolgee/tolgee-platform/compare/v3.127.0...v3.127.1) (2025-08-13)


### Bug Fixes

* report suggestions settings change ([#3200](https://github.com/tolgee/tolgee-platform/issues/3200)) ([59640c7](https://github.com/tolgee/tolgee-platform/commit/59640c74b2a1ac0e67d62d42219c9f97838ce6bd))

# [3.127.0](https://github.com/tolgee/tolgee-platform/compare/v3.126.0...v3.127.0) (2025-08-12)


### Features

* suggestions ([#3134](https://github.com/tolgee/tolgee-platform/issues/3134)) ([369fa3d](https://github.com/tolgee/tolgee-platform/commit/369fa3ddcc3acbcf648020870ee985411f34867f))

# [3.126.0](https://github.com/tolgee/tolgee-platform/compare/v3.125.1...v3.126.0) (2025-08-08)


### Features

* support reasoning effort ([#3197](https://github.com/tolgee/tolgee-platform/issues/3197)) ([5166898](https://github.com/tolgee/tolgee-platform/commit/51668986633987cc36e02f47c37e98c1ed3f8dda))

## [3.125.1](https://github.com/tolgee/tolgee-platform/compare/v3.125.0...v3.125.1) (2025-07-30)


### Bug Fixes

* Server configuration property generation ([#3184](https://github.com/tolgee/tolgee-platform/issues/3184)) ([384b424](https://github.com/tolgee/tolgee-platform/commit/384b4243a76aa89d046515472f90969f197475ba))

# [3.125.0](https://github.com/tolgee/tolgee-platform/compare/v3.124.0...v3.125.0) (2025-07-28)


### Features

* labels release preparation ([#3182](https://github.com/tolgee/tolgee-platform/issues/3182)) ([8bec72c](https://github.com/tolgee/tolgee-platform/commit/8bec72c2853df8f26a14c985d946b2c536d52c77))

# [3.124.0](https://github.com/tolgee/tolgee-platform/compare/v3.123.17...v3.124.0) (2025-07-28)


### Features

* translation labels ([#3181](https://github.com/tolgee/tolgee-platform/issues/3181)) ([c9e6b6d](https://github.com/tolgee/tolgee-platform/commit/c9e6b6dce9c31143794684f8227b7f1fa00adbfb)), closes [#3075](https://github.com/tolgee/tolgee-platform/issues/3075)

## [3.123.17](https://github.com/tolgee/tolgee-platform/compare/v3.123.16...v3.123.17) (2025-07-23)


### Bug Fixes

* namespace collision export behavior ([#3166](https://github.com/tolgee/tolgee-platform/issues/3166)) ([f08ab11](https://github.com/tolgee/tolgee-platform/commit/f08ab112f5713c19d91559a2d6858eb1d0134de4))

## [3.123.16](https://github.com/tolgee/tolgee-platform/compare/v3.123.15...v3.123.16) (2025-07-08)


### Bug Fixes

* ImportFile issue: handle propely when empty string is passed as issue param value ([#3149](https://github.com/tolgee/tolgee-platform/issues/3149)) ([a60467d](https://github.com/tolgee/tolgee-platform/commit/a60467d22a71245047907c563e2d8b1fcb579b61))

## [3.123.15](https://github.com/tolgee/tolgee-platform/compare/v3.123.14...v3.123.15) (2025-07-03)


### Bug Fixes

* add new banner about glossaries and ai playground ([#3161](https://github.com/tolgee/tolgee-platform/issues/3161)) ([96ac384](https://github.com/tolgee/tolgee-platform/commit/96ac3847e0de006148a9a53e4dbbb1507a0cd26f))

## [3.123.14](https://github.com/tolgee/tolgee-platform/compare/v3.123.13...v3.123.14) (2025-07-02)


### Bug Fixes

* remove temperature argument to be compatible with newer models ([#3150](https://github.com/tolgee/tolgee-platform/issues/3150)) ([622eb47](https://github.com/tolgee/tolgee-platform/commit/622eb4755ad7afe0d90d3f4f21b2cce931bf5645))

## [3.123.13](https://github.com/tolgee/tolgee-platform/compare/v3.123.12...v3.123.13) (2025-07-01)


### Bug Fixes

* ignore broken pipe exceptions ([#3156](https://github.com/tolgee/tolgee-platform/issues/3156)) ([ea4b53c](https://github.com/tolgee/tolgee-platform/commit/ea4b53c35f707218028a20eb04435cbad4246a7c))

## [3.123.12](https://github.com/tolgee/tolgee-platform/compare/v3.123.11...v3.123.12) (2025-06-27)


### Bug Fixes

* ai-playground usability fixes ([#3153](https://github.com/tolgee/tolgee-platform/issues/3153)) ([7a21bf2](https://github.com/tolgee/tolgee-platform/commit/7a21bf2c6f54ef67f0932d8b5c5a7f2a40645f9f))

## [3.123.11](https://github.com/tolgee/tolgee-platform/compare/v3.123.10...v3.123.11) (2025-06-27)


### Bug Fixes

* ContentDeliveryConfig: missing migration for structure delimiter ([#3154](https://github.com/tolgee/tolgee-platform/issues/3154)) ([d15e561](https://github.com/tolgee/tolgee-platform/commit/d15e561cae987370df98cc745b162b2c9e9ec2e9))

## [3.123.10](https://github.com/tolgee/tolgee-platform/compare/v3.123.9...v3.123.10) (2025-06-25)


### Bug Fixes

* project hard delete must also remove import settings and unlink glossaries ([#3147](https://github.com/tolgee/tolgee-platform/issues/3147)) ([77cb6cd](https://github.com/tolgee/tolgee-platform/commit/77cb6cd693c575072dca5e357bcf1b9b898b343f))

## [3.123.9](https://github.com/tolgee/tolgee-platform/compare/v3.123.8...v3.123.9) (2025-06-25)


### Bug Fixes

* organizations administration: properly detect search param type when search is null ([#3148](https://github.com/tolgee/tolgee-platform/issues/3148)) ([316674b](https://github.com/tolgee/tolgee-platform/commit/316674b261eaee073dd747a58197d022f188aeee))

## [3.123.8](https://github.com/tolgee/tolgee-platform/compare/v3.123.7...v3.123.8) (2025-06-24)


### Bug Fixes

* properly remove related import conflicts when deleting language ([#3140](https://github.com/tolgee/tolgee-platform/issues/3140)) ([38dc8cd](https://github.com/tolgee/tolgee-platform/commit/38dc8cd1a26cf12caf9fdf34e333630dafd14c5e))

## [3.123.7](https://github.com/tolgee/tolgee-platform/compare/v3.123.6...v3.123.7) (2025-06-24)


### Bug Fixes

* PathParser: properly handle escape character at the end of the string ([#3143](https://github.com/tolgee/tolgee-platform/issues/3143)) ([7accc7f](https://github.com/tolgee/tolgee-platform/commit/7accc7f40af5de33c2371a5b9573e15b0db47acb))

## [3.123.6](https://github.com/tolgee/tolgee-platform/compare/v3.123.5...v3.123.6) (2025-06-23)


### Bug Fixes

* formality not supported error ([#3145](https://github.com/tolgee/tolgee-platform/issues/3145)) ([0e064a9](https://github.com/tolgee/tolgee-platform/commit/0e064a989aea84310a472284cc950e27d2b9557f))

## [3.123.5](https://github.com/tolgee/tolgee-platform/compare/v3.123.4...v3.123.5) (2025-06-19)


### Bug Fixes

* properly parse incoming chunks of data in useNdJsonStreamedMutation ([#3135](https://github.com/tolgee/tolgee-platform/issues/3135)) ([9c090f8](https://github.com/tolgee/tolgee-platform/commit/9c090f8e7ed03896607e7e6230f00ebdaac69a93))

## [3.123.4](https://github.com/tolgee/tolgee-platform/compare/v3.123.3...v3.123.4) (2025-06-19)


### Bug Fixes

* update base docker image ([#3130](https://github.com/tolgee/tolgee-platform/issues/3130)) ([14ea36b](https://github.com/tolgee/tolgee-platform/commit/14ea36b6d2ecc5d17b90b3b9397b8681e2f5218a))

## [3.123.3](https://github.com/tolgee/tolgee-platform/compare/v3.123.2...v3.123.3) (2025-06-18)


### Bug Fixes

* update opencsv library to 5.11.1 ([#3133](https://github.com/tolgee/tolgee-platform/issues/3133)) ([d98fd6c](https://github.com/tolgee/tolgee-platform/commit/d98fd6cb341a5093e1d034f3965489a12c955956))

## [3.123.2](https://github.com/tolgee/tolgee-platform/compare/v3.123.1...v3.123.2) (2025-06-16)


### Bug Fixes

* import with meta without creating new keys  ([#3000](https://github.com/tolgee/tolgee-platform/issues/3000)) ([#3113](https://github.com/tolgee/tolgee-platform/issues/3113)) ([d266ce3](https://github.com/tolgee/tolgee-platform/commit/d266ce3418b8f4a1fd81acc4b6f32eb52ecdf6b4)), closes [/github.com/tolgee/tolgee-platform/issues/3000#issuecomment-2865753203](https://github.com//github.com/tolgee/tolgee-platform/issues/3000/issues/issuecomment-2865753203)

## [3.123.1](https://github.com/tolgee/tolgee-platform/compare/v3.123.0...v3.123.1) (2025-06-16)


### Bug Fixes

* improve error handling + project deletion error ([#3124](https://github.com/tolgee/tolgee-platform/issues/3124)) ([a0630ba](https://github.com/tolgee/tolgee-platform/commit/a0630ba59e9a6c54de5f2839d4433a62aa8d4b8c))

# [3.123.0](https://github.com/tolgee/tolgee-platform/compare/v3.122.1...v3.123.0) (2025-06-16)


### Bug Fixes

* Store activity for glossaries ([#3128](https://github.com/tolgee/tolgee-platform/issues/3128)) ([8e7c1fb](https://github.com/tolgee/tolgee-platform/commit/8e7c1fbe265cc5d8ae43bc9176639097227cf98d))


### Features

* add glossary_id for deepl usage ([#3122](https://github.com/tolgee/tolgee-platform/issues/3122)) ([e22ddb4](https://github.com/tolgee/tolgee-platform/commit/e22ddb4569fec57678dd1df060c9c4818fa24f76))

## [3.122.1](https://github.com/tolgee/tolgee-platform/compare/v3.122.0...v3.122.1) (2025-06-11)


### Bug Fixes

* Fixed plan's unlimited metrics showed as critical ([#3123](https://github.com/tolgee/tolgee-platform/issues/3123)) ([f01d47f](https://github.com/tolgee/tolgee-platform/commit/f01d47f37d07ff8b8a8ceabc342f0176daa7676b))

# [3.122.0](https://github.com/tolgee/tolgee-platform/compare/v3.121.1...v3.122.0) (2025-06-11)


### Features

* more llm providers ([#3118](https://github.com/tolgee/tolgee-platform/issues/3118)) ([ea1507b](https://github.com/tolgee/tolgee-platform/commit/ea1507b0add2e3abad046a0ac38c449b568f1cbf))

## [3.121.1](https://github.com/tolgee/tolgee-platform/compare/v3.121.0...v3.121.1) (2025-06-10)


### Bug Fixes

* conditional glossaries load only if the feature is available ([#3115](https://github.com/tolgee/tolgee-platform/issues/3115)) ([bbbff24](https://github.com/tolgee/tolgee-platform/commit/bbbff24a16dabc79f47e705481d279c0552e9e58))
* Removing escape characters in the key name can lead to errors ([#3119](https://github.com/tolgee/tolgee-platform/issues/3119)) ([5ed1dfe](https://github.com/tolgee/tolgee-platform/commit/5ed1dfeaff36423552b0316d7caa7b49012e0de3))

# [3.121.0](https://github.com/tolgee/tolgee-platform/compare/v3.120.0...v3.121.0) (2025-06-09)


### Features

* playground + glossaries ([#3109](https://github.com/tolgee/tolgee-platform/issues/3109)) ([fba6e9b](https://github.com/tolgee/tolgee-platform/commit/fba6e9bb0c439f69cf2b952228dde7ba58405feb))

# [3.120.0](https://github.com/tolgee/tolgee-platform/compare/v3.119.4...v3.120.0) (2025-06-04)


### Features

* scope namespaces when importing (support is needed for the CLI) ([#3093](https://github.com/tolgee/tolgee-platform/issues/3093)) ([ed4639f](https://github.com/tolgee/tolgee-platform/commit/ed4639f0d612282e1fe40a97d511ccd0084a8b48))

## [3.119.4](https://github.com/tolgee/tolgee-platform/compare/v3.119.3...v3.119.4) (2025-06-04)


### Bug Fixes

* unreal Engine documentation update ([#3095](https://github.com/tolgee/tolgee-platform/issues/3095)) ([54eb77e](https://github.com/tolgee/tolgee-platform/commit/54eb77eb6dcd53f5d2911f40227d43e187219ffe))

## [3.119.3](https://github.com/tolgee/tolgee-platform/compare/v3.119.2...v3.119.3) (2025-05-30)


### Bug Fixes

* Configure YAML ObjectMapper with custom settings: disable doc start markers and line splitting, enable literal block style ([#3094](https://github.com/tolgee/tolgee-platform/issues/3094)) ([4f279e5](https://github.com/tolgee/tolgee-platform/commit/4f279e5e844be6394be8683e774672bc806f753a)), closes [#3020](https://github.com/tolgee/tolgee-platform/issues/3020)

## [3.119.2](https://github.com/tolgee/tolgee-platform/compare/v3.119.1...v3.119.2) (2025-05-29)


### Bug Fixes

* fetch all namespaces in filters ([#3078](https://github.com/tolgee/tolgee-platform/issues/3078)) ([450d4a5](https://github.com/tolgee/tolgee-platform/commit/450d4a5e7cbbac12484edf738eaa5dfa7ce1dbba))

## [3.119.1](https://github.com/tolgee/tolgee-platform/compare/v3.119.0...v3.119.1) (2025-05-20)


### Bug Fixes

* enable session recording in PostHog initialization ([#3080](https://github.com/tolgee/tolgee-platform/issues/3080)) ([ac65138](https://github.com/tolgee/tolgee-platform/commit/ac651388b1f51578bd37c6355b8876abd2861315))

# [3.119.0](https://github.com/tolgee/tolgee-platform/compare/v3.118.1...v3.119.0) (2025-05-12)


### Features

* Billing plans unassigning and cancelling ([#3062](https://github.com/tolgee/tolgee-platform/issues/3062)) ([e802234](https://github.com/tolgee/tolgee-platform/commit/e8022344ec10994bef1ecf97e6a15dad936393a6))

## [3.118.1](https://github.com/tolgee/tolgee-platform/compare/v3.118.0...v3.118.1) (2025-05-09)


### Bug Fixes

* make S3 content storage path nullable and handle default value ([#3063](https://github.com/tolgee/tolgee-platform/issues/3063)) ([f5cb5d7](https://github.com/tolgee/tolgee-platform/commit/f5cb5d787b5e93a3493d11d2202b56714cbe656a))

# [3.118.0](https://github.com/tolgee/tolgee-platform/compare/v3.117.0...v3.118.0) (2025-05-07)


### Features

* publish to s3 subfolder ([#2941](https://github.com/tolgee/tolgee-platform/issues/2941)) ([d0439af](https://github.com/tolgee/tolgee-platform/commit/d0439af153cb73a5fa374c7b1d4736d452827f96))

# [3.117.0](https://github.com/tolgee/tolgee-platform/compare/v3.116.3...v3.117.0) (2025-05-07)


### Bug Fixes

* handle null search parameter in OrganizationRepository query ([#3059](https://github.com/tolgee/tolgee-platform/issues/3059)) ([f579721](https://github.com/tolgee/tolgee-platform/commit/f579721ba806374136fcc1e800991cb1e91f76a2))


### Features

* Add markdown to key descriptions ([#3051](https://github.com/tolgee/tolgee-platform/issues/3051)) ([681c7d9](https://github.com/tolgee/tolgee-platform/commit/681c7d958baee23e4c0e080616113f362db37c00))

## [3.116.3](https://github.com/tolgee/tolgee-platform/compare/v3.116.2...v3.116.3) (2025-05-07)


### Bug Fixes

* add stricter pattern for projectId urls and handle NumberFormatException if organizationId or projectId contain non-numeric values ([#3015](https://github.com/tolgee/tolgee-platform/issues/3015)) ([9232ca8](https://github.com/tolgee/tolgee-platform/commit/9232ca88b035cab457ee5c1a25f72d338b75059a))

## [3.116.2](https://github.com/tolgee/tolgee-platform/compare/v3.116.1...v3.116.2) (2025-05-07)


### Bug Fixes

* Normalize content root prefix in AWS CloudFront cache purging ([#3007](https://github.com/tolgee/tolgee-platform/issues/3007)) ([50cec35](https://github.com/tolgee/tolgee-platform/commit/50cec35ee377fb95a62b184259462ee4f10ba0ee)), closes [#2988](https://github.com/tolgee/tolgee-platform/issues/2988)
* Self-hosted free plan MT credit issue > user's being logged out ([#3049](https://github.com/tolgee/tolgee-platform/issues/3049)) ([656fd60](https://github.com/tolgee/tolgee-platform/commit/656fd604a9c6f0dfd020a33da3326a17fca7b96c))

## [3.116.1](https://github.com/tolgee/tolgee-platform/compare/v3.116.0...v3.116.1) (2025-05-01)


### Bug Fixes

* Stop subscription plan edit from freezing ([#3048](https://github.com/tolgee/tolgee-platform/issues/3048)) ([5b340d9](https://github.com/tolgee/tolgee-platform/commit/5b340d923b5df4cebf9c1c64309ea7d6c3540c68))

# [3.116.0](https://github.com/tolgee/tolgee-platform/compare/v3.115.0...v3.116.0) (2025-04-30)


### Features

* Add maintainer organization role ([#3043](https://github.com/tolgee/tolgee-platform/issues/3043)) ([2b628a0](https://github.com/tolgee/tolgee-platform/commit/2b628a085da1af2251d7d13da13fd61aa3aeb716)), closes [#3016](https://github.com/tolgee/tolgee-platform/issues/3016)

# [3.115.0](https://github.com/tolgee/tolgee-platform/compare/v3.114.4...v3.115.0) (2025-04-29)


### Features

* Add keys/strings as a metric ([#2942](https://github.com/tolgee/tolgee-platform/issues/2942)) ([4ba8027](https://github.com/tolgee/tolgee-platform/commit/4ba8027ad01051e291330d1e038f9ef3bebd7723))

## [3.114.4](https://github.com/tolgee/tolgee-platform/compare/v3.114.3...v3.114.4) (2025-04-14)


### Bug Fixes

* tests in TranslationSuggestionControllerStreamingTest randomly failing with ConcurrentModificationException ([#3036](https://github.com/tolgee/tolgee-platform/issues/3036)) ([797de9f](https://github.com/tolgee/tolgee-platform/commit/797de9f791726bd4bf5851e5091d6df2ed6bcda9))

## [3.114.3](https://github.com/tolgee/tolgee-platform/compare/v3.114.2...v3.114.3) (2025-04-12)


### Bug Fixes

* body width as basis for other calculations instead of window size ([#3032](https://github.com/tolgee/tolgee-platform/issues/3032)) ([b2e9cc3](https://github.com/tolgee/tolgee-platform/commit/b2e9cc3c0919b579324fa6dc7f10f1e9d1c0c7ee))

## [3.114.2](https://github.com/tolgee/tolgee-platform/compare/v3.114.1...v3.114.2) (2025-04-10)


### Bug Fixes

* Billing administration menu items not filtered ([#3037](https://github.com/tolgee/tolgee-platform/issues/3037)) ([c7a6f1f](https://github.com/tolgee/tolgee-platform/commit/c7a6f1fd34d29e3ab8e9f55ea4fcfbe8d78121f3))

## [3.114.1](https://github.com/tolgee/tolgee-platform/compare/v3.114.0...v3.114.1) (2025-04-09)


### Bug Fixes

* translations table scrollers ([#3030](https://github.com/tolgee/tolgee-platform/issues/3030)) ([47e6ee4](https://github.com/tolgee/tolgee-platform/commit/47e6ee4346a0f43fd316e5ac37ad82a827199ceb))

# [3.114.0](https://github.com/tolgee/tolgee-platform/compare/v3.113.2...v3.114.0) (2025-04-01)


### Features

* Add translation update time to the stats endpoint ([#3018](https://github.com/tolgee/tolgee-platform/issues/3018)) ([99ce9d7](https://github.com/tolgee/tolgee-platform/commit/99ce9d73396bfc09413146a49f5a1bbda3605b67)), closes [#3008](https://github.com/tolgee/tolgee-platform/issues/3008)

## [3.113.2](https://github.com/tolgee/tolgee-platform/compare/v3.113.1...v3.113.2) (2025-03-26)


### Bug Fixes

* sort languages in selectbox by base and name ([#3014](https://github.com/tolgee/tolgee-platform/issues/3014)) ([2add346](https://github.com/tolgee/tolgee-platform/commit/2add3469f1cf5f7de5e3f3bbcdc482f1bad32fcd))

## [3.113.1](https://github.com/tolgee/tolgee-platform/compare/v3.113.0...v3.113.1) (2025-03-26)


### Bug Fixes

* infinite global loading + namespace search padding ([#3012](https://github.com/tolgee/tolgee-platform/issues/3012)) ([9064b79](https://github.com/tolgee/tolgee-platform/commit/9064b798e4993965cf44381b09f7c364fa580f73))

# [3.113.0](https://github.com/tolgee/tolgee-platform/compare/v3.112.0...v3.113.0) (2025-03-20)


### Features

* new filters ([#2999](https://github.com/tolgee/tolgee-platform/issues/2999)) ([4f8197c](https://github.com/tolgee/tolgee-platform/commit/4f8197c27bbb2687a9a3db2a34a37168e9133fab))

# [3.112.0](https://github.com/tolgee/tolgee-platform/compare/v3.111.3...v3.112.0) (2025-03-17)


### Features

* add CloudFront cache purger ([#2988](https://github.com/tolgee/tolgee-platform/issues/2988)) ([98d802c](https://github.com/tolgee/tolgee-platform/commit/98d802c9cfef603e15e43fae8a7a373e2a61de6f))
* Escaping Tags in XLIFF ([#2936](https://github.com/tolgee/tolgee-platform/issues/2936)) ([a5f44a5](https://github.com/tolgee/tolgee-platform/commit/a5f44a53e9f1805c6c839ea12fd0278e7be11520)), closes [#2912](https://github.com/tolgee/tolgee-platform/issues/2912) [#2912](https://github.com/tolgee/tolgee-platform/issues/2912)

## [3.111.3](https://github.com/tolgee/tolgee-platform/compare/v3.111.2...v3.111.3) (2025-03-17)


### Bug Fixes

* update docker image and fix docker build cache ([#2993](https://github.com/tolgee/tolgee-platform/issues/2993)) ([3948507](https://github.com/tolgee/tolgee-platform/commit/3948507ea618708063200f86ea4c82b8b23a5047))

## [3.111.2](https://github.com/tolgee/tolgee-platform/compare/v3.111.1...v3.111.2) (2025-03-16)


### Bug Fixes

* properly handle unauthenticated requests in email and sso interceptor ([#2995](https://github.com/tolgee/tolgee-platform/issues/2995)) ([79a6f0b](https://github.com/tolgee/tolgee-platform/commit/79a6f0b02cb2ccb9618c6d050507bc463f0c4d7c))

## [3.111.1](https://github.com/tolgee/tolgee-platform/compare/v3.111.0...v3.111.1) (2025-03-15)


### Bug Fixes

* Ignore screenshot paths for new interceptors ([#2997](https://github.com/tolgee/tolgee-platform/issues/2997)) ([b5186d3](https://github.com/tolgee/tolgee-platform/commit/b5186d3b3460513fb28e3614dd4257810b8e959f))

# [3.111.0](https://github.com/tolgee/tolgee-platform/compare/v3.110.2...v3.111.0) (2025-03-14)


### Features

* third party authentication provider change ([#2929](https://github.com/tolgee/tolgee-platform/issues/2929)) ([5b6c80f](https://github.com/tolgee/tolgee-platform/commit/5b6c80faab6a6568e59125ffc0a0a0143d2335d6)), closes [#2913](https://github.com/tolgee/tolgee-platform/issues/2913)

## [3.110.2](https://github.com/tolgee/tolgee-platform/compare/v3.110.1...v3.110.2) (2025-03-14)


### Bug Fixes

* Make past due active status ([5d74421](https://github.com/tolgee/tolgee-platform/commit/5d7442199f98163e23151e4750885cbc5cf81a94))

## [3.110.1](https://github.com/tolgee/tolgee-platform/compare/v3.110.0...v3.110.1) (2025-03-14)


### Bug Fixes

* translation sorting ([#2991](https://github.com/tolgee/tolgee-platform/issues/2991)) ([943ec53](https://github.com/tolgee/tolgee-platform/commit/943ec5374c73f239908fef036ae2edb57e22f64c))

# [3.110.0](https://github.com/tolgee/tolgee-platform/compare/v3.109.3...v3.110.0) (2025-03-13)


### Features

* ability to sort keys ([#2978](https://github.com/tolgee/tolgee-platform/issues/2978)) ([9182bec](https://github.com/tolgee/tolgee-platform/commit/9182bece54b0e62d1fd640dc2990f3e4f4698a14))

## [3.109.3](https://github.com/tolgee/tolgee-platform/compare/v3.109.2...v3.109.3) (2025-03-12)


### Bug Fixes

* avoid subscribing to ws channel while ws is disconnecting ([#2985](https://github.com/tolgee/tolgee-platform/issues/2985)) ([7e913cf](https://github.com/tolgee/tolgee-platform/commit/7e913cf6a1bf1fb28accc71c63430aba086b54ed)), closes [#2980](https://github.com/tolgee/tolgee-platform/issues/2980)

## [3.109.2](https://github.com/tolgee/tolgee-platform/compare/v3.109.1...v3.109.2) (2025-03-12)


### Bug Fixes

* add XML parsing error fallback ([#2984](https://github.com/tolgee/tolgee-platform/issues/2984)) ([2bcd79c](https://github.com/tolgee/tolgee-platform/commit/2bcd79c4a6b89b1214a52b495fdc2f3ae2a5daf1)), closes [#2967](https://github.com/tolgee/tolgee-platform/issues/2967)

## [3.109.1](https://github.com/tolgee/tolgee-platform/compare/v3.109.0...v3.109.1) (2025-03-12)


### Bug Fixes

* Permission error on trial plans ([#2982](https://github.com/tolgee/tolgee-platform/issues/2982)) ([f451fec](https://github.com/tolgee/tolgee-platform/commit/f451fec8eec4632275a7f32518cc671df95fe9e4))

# [3.109.0](https://github.com/tolgee/tolgee-platform/compare/v3.108.0...v3.109.0) (2025-03-11)


### Features

* task improvements ([#2956](https://github.com/tolgee/tolgee-platform/issues/2956)) ([279da6c](https://github.com/tolgee/tolgee-platform/commit/279da6c25df1bdaf3fca4ebd69982b0bda2bd636))

# [3.108.0](https://github.com/tolgee/tolgee-platform/compare/v3.107.0...v3.108.0) (2025-03-04)


### Features

* make task name optional ([#2948](https://github.com/tolgee/tolgee-platform/issues/2948)) ([2dcac95](https://github.com/tolgee/tolgee-platform/commit/2dcac955715951aaf61b3625f16e6d2ffccf2a4f))

# [3.107.0](https://github.com/tolgee/tolgee-platform/compare/v3.106.1...v3.107.0) (2025-03-03)


### Bug Fixes

* use lowercase for anchors ([#2963](https://github.com/tolgee/tolgee-platform/issues/2963)) ([5e1ac1e](https://github.com/tolgee/tolgee-platform/commit/5e1ac1e2c313207971f37e652055f0ea30b20de8))


### Features

* Notifications ([#2839](https://github.com/tolgee/tolgee-platform/issues/2839)) ([7916a12](https://github.com/tolgee/tolgee-platform/commit/7916a1297bf392dc32b0a8802687d8b1a963656d)), closes [#2577](https://github.com/tolgee/tolgee-platform/issues/2577)

## [3.106.1](https://github.com/tolgee/tolgee-platform/compare/v3.106.0...v3.106.1) (2025-02-28)


### Bug Fixes

* organization avatar ([#2957](https://github.com/tolgee/tolgee-platform/issues/2957)) ([5cde78a](https://github.com/tolgee/tolgee-platform/commit/5cde78abf89f7ba669634187fd0f844cda7cab74))

# [3.106.0](https://github.com/tolgee/tolgee-platform/compare/v3.105.2...v3.106.0) (2025-02-27)


### Bug Fixes

* add sso user to organization explicitly - fixes accepting project invitations during signup ([#2954](https://github.com/tolgee/tolgee-platform/issues/2954)) ([f7e45bb](https://github.com/tolgee/tolgee-platform/commit/f7e45bb70060fd549597076bda370139e6315f40))


### Features

* Configurable selected languages limit ([#2953](https://github.com/tolgee/tolgee-platform/issues/2953)) ([915b29f](https://github.com/tolgee/tolgee-platform/commit/915b29fca128c3d162d1c8683430a97ee029ef17))

## [3.105.2](https://github.com/tolgee/tolgee-platform/compare/v3.105.1...v3.105.2) (2025-02-26)


### Bug Fixes

* allow invites for managed accounts for projects owned by correct organization ([#2946](https://github.com/tolgee/tolgee-platform/issues/2946)) ([e90135e](https://github.com/tolgee/tolgee-platform/commit/e90135e9b2294573ec65705edc56f0ecc5ef0d06))

## [3.105.1](https://github.com/tolgee/tolgee-platform/compare/v3.105.0...v3.105.1) (2025-02-25)


### Bug Fixes

* many language references in activity ([#2944](https://github.com/tolgee/tolgee-platform/issues/2944)) ([3f0cd2a](https://github.com/tolgee/tolgee-platform/commit/3f0cd2a058ad27b44439be089ead39b1c36d36b8))

# [3.105.0](https://github.com/tolgee/tolgee-platform/compare/v3.104.2...v3.105.0) (2025-02-25)


### Features

* Search by ID in administration organizations ([#2939](https://github.com/tolgee/tolgee-platform/issues/2939)) ([009fff2](https://github.com/tolgee/tolgee-platform/commit/009fff2bb4bb8a4fa71942d905ce0636a4db9b8b))

## [3.104.2](https://github.com/tolgee/tolgee-platform/compare/v3.104.1...v3.104.2) (2025-02-24)


### Bug Fixes

* reuse existing db entry for auth provider change request instead of deleting existing entry ([#2940](https://github.com/tolgee/tolgee-platform/issues/2940)) ([9d16c33](https://github.com/tolgee/tolgee-platform/commit/9d16c334adeac52c94407590a0589ba0c99659a4))

## [3.104.1](https://github.com/tolgee/tolgee-platform/compare/v3.104.0...v3.104.1) (2025-02-24)


### Bug Fixes

* hide user tasks requests error ([#2938](https://github.com/tolgee/tolgee-platform/issues/2938)) ([50e168d](https://github.com/tolgee/tolgee-platform/commit/50e168d51a024c9f707cc7eb01b44e4d13d025c2))

# [3.104.0](https://github.com/tolgee/tolgee-platform/compare/v3.103.2...v3.104.0) (2025-02-24)


### Features

* Split MT credit consumption logic to public and billing ([#2931](https://github.com/tolgee/tolgee-platform/issues/2931)) ([d6716ac](https://github.com/tolgee/tolgee-platform/commit/d6716ac1abeb903f5de6d1b09f35039704d1c189))

## [3.103.2](https://github.com/tolgee/tolgee-platform/compare/v3.103.1...v3.103.2) (2025-02-24)


### Bug Fixes

* Adjust height threshold for Firefox compatibility ([#2927](https://github.com/tolgee/tolgee-platform/issues/2927)) ([661368f](https://github.com/tolgee/tolgee-platform/commit/661368fb9da2f7cfb642af446ccdfe1fff9362ba)), closes [#2924](https://github.com/tolgee/tolgee-platform/issues/2924) [#2924](https://github.com/tolgee/tolgee-platform/issues/2924)

## [3.103.1](https://github.com/tolgee/tolgee-platform/compare/v3.103.0...v3.103.1) (2025-02-23)


### Bug Fixes

* Japanese static data load ([#2933](https://github.com/tolgee/tolgee-platform/issues/2933)) ([59f860b](https://github.com/tolgee/tolgee-platform/commit/59f860b3b05119bb2dcb35c4ebffb7145573dd3d))

# [3.103.0](https://github.com/tolgee/tolgee-platform/compare/v3.102.2...v3.103.0) (2025-02-21)


### Features

* add japanese localization ([#2932](https://github.com/tolgee/tolgee-platform/issues/2932)) ([6db72c8](https://github.com/tolgee/tolgee-platform/commit/6db72c80141bc502256712778875e9beab56f892))

## [3.102.2](https://github.com/tolgee/tolgee-platform/compare/v3.102.1...v3.102.2) (2025-02-20)


### Bug Fixes

* Prevent assigning non-active plans ([8f85996](https://github.com/tolgee/tolgee-platform/commit/8f85996c3b7eaddb5cf1c384558154bb661cec22))

## [3.102.1](https://github.com/tolgee/tolgee-platform/compare/v3.102.0...v3.102.1) (2025-02-20)


### Bug Fixes

* NPE in Slack integration. ([b963bc5](https://github.com/tolgee/tolgee-platform/commit/b963bc564554cb0f2d61b676ec08c9b8a5ad2e2e))

# [3.102.0](https://github.com/tolgee/tolgee-platform/compare/v3.101.3...v3.102.0) (2025-02-20)


### Bug Fixes

* Add tests & final touch ([4f9483d](https://github.com/tolgee/tolgee-platform/commit/4f9483d1ab844adc741a1b49662b74f9e5d18066))
* Build ([fe5d435](https://github.com/tolgee/tolgee-platform/commit/fe5d4351e5e892f89116c523b773dffebc134bc6))
* Demo feedback issues ([b9cae0e](https://github.com/tolgee/tolgee-platform/commit/b9cae0e2102e753b6ed5a9400a0be81c51ce5ccd))
* Enable canceling trial early and subscribing to a real plan ([0041654](https://github.com/tolgee/tolgee-platform/commit/0041654217306444ed2fbcec004291cafb6557f3))
* Free trials and tests ([ecd0259](https://github.com/tolgee/tolgee-platform/commit/ecd0259507e9a8b8bc1c59f06670ac4b68dcf46e))
* Improvements, fixes and e2e test ([91bcb63](https://github.com/tolgee/tolgee-platform/commit/91bcb63a0ce5b9f7bd66002b8ce19de7b5cdd383))
* Limit trials ([78db1e4](https://github.com/tolgee/tolgee-platform/commit/78db1e4f7143e8dcde3800a1e17371590494931e))
* Make scheduling working correctly ([62cc7b3](https://github.com/tolgee/tolgee-platform/commit/62cc7b3c10defe010d4a5acf562c6b4783a31bcf))
* Proper limit error & Test the limits ([9f38006](https://github.com/tolgee/tolgee-platform/commit/9f38006041eb1f70984b24d9dd36a242105ae47d))
* remove it ([a747154](https://github.com/tolgee/tolgee-platform/commit/a747154d0e057472b55e30ab67548084f6d0bc44))
* Remove the trial subscription on create event & test it ([e46e9d6](https://github.com/tolgee/tolgee-platform/commit/e46e9d6c67b6ea0493df5a43394021f002366c83))
* Test trial limit reaching message & fixes ([ec2bf08](https://github.com/tolgee/tolgee-platform/commit/ec2bf081195a4313dbd0bc03c916d41219296313))
* Trial announcement ([41fcbb2](https://github.com/tolgee/tolgee-platform/commit/41fcbb2bfb06c7e4fc947747e4185ac3545d555d))
* Trial badge ([b958c5e](https://github.com/tolgee/tolgee-platform/commit/b958c5ec9f6f9d4690369ad50e675109da2de59f))
* Update schema ([6daab14](https://github.com/tolgee/tolgee-platform/commit/6daab14a535450b76d6245e4916724f5bcc07380))


### Features

* All types of free trial with notice ([5b467de](https://github.com/tolgee/tolgee-platform/commit/5b467deb2714cce3a0a3ced319a927ea71dd2440))
* Cloud billing, trials and admin > working ([1c42785](https://github.com/tolgee/tolgee-platform/commit/1c427854009ed74604e0a9db78e8b1c1c579a29c))
* Free trial & administration subscriptions view ([75c713e](https://github.com/tolgee/tolgee-platform/commit/75c713e0b92de5b72ad2d5df92666b2e45b5e2b5))
* Free trial assigment & end handling ([2e1fe6c](https://github.com/tolgee/tolgee-platform/commit/2e1fe6ca0e36599181836d217f17af558e8e808f))
* Remove all trial renew logic ([c2786ca](https://github.com/tolgee/tolgee-platform/commit/c2786cab10236dd4854d24940944e5d25b0988a0))
* Send e-mail about expiration & improvements ([805a933](https://github.com/tolgee/tolgee-platform/commit/805a93305d27495df70774639dfe55c4ba50655d))
* Send e-mail about expiration > Tests and fixes ([1e7af67](https://github.com/tolgee/tolgee-platform/commit/1e7af67c3768bdf0e595d96b7537b0413bee9b40))
* Server task runner (draft) ([eee7a2f](https://github.com/tolgee/tolgee-platform/commit/eee7a2f6e86cefd5f24dc4f1e9055c242714a9ac))
* Simplify trial messaging & fix e-mails ([62a7ee0](https://github.com/tolgee/tolgee-platform/commit/62a7ee0a8b78af4cf2394fe0b454329a16575cf9))
* trial info popover ([1a11f2f](https://github.com/tolgee/tolgee-platform/commit/1a11f2fe1b2d2f8849ec7fb8d5b2b9e0b7158370))
* Trials frontend > untested ([cb6bcce](https://github.com/tolgee/tolgee-platform/commit/cb6bcce58512fde86bb7701308181b5f7be870dc))

## [3.101.3](https://github.com/tolgee/tolgee-platform/compare/v3.101.2...v3.101.3) (2025-02-20)


### Bug Fixes

* Batch slack spamming > not working test ([115832e](https://github.com/tolgee/tolgee-platform/commit/115832e001263289ac3942f16b62683f167bcd6d))
* Fix tests ([0322633](https://github.com/tolgee/tolgee-platform/commit/03226336a5461a786f056d740f81ad89fce4e3ae))
* Fix tests & little refactor ([7f90736](https://github.com/tolgee/tolgee-platform/commit/7f90736d2baeb9af2f571bac81e6e7962b0593f7))
* Fix the spamming > batch operation automation is not executed until the batch operation completes and merges the activity ([69fb908](https://github.com/tolgee/tolgee-platform/commit/69fb908af88b31901d5e5bb8507ac8dd863f34ec))
* spamming on TRANSLATION_DATA_MODIFICATION operation & tests ([ef27132](https://github.com/tolgee/tolgee-platform/commit/ef271328c10c8d9e3d4e95d7ca5af4846fe3c9a3))
* The explicit message sending bug and tests ([3bf51b9](https://github.com/tolgee/tolgee-platform/commit/3bf51b9ecd2b5b16823618994208ffa24019e564))

## [3.101.2](https://github.com/tolgee/tolgee-platform/compare/v3.101.1...v3.101.2) (2025-02-19)


### Bug Fixes

* update netty dependency ([#2922](https://github.com/tolgee/tolgee-platform/issues/2922)) ([c74bad6](https://github.com/tolgee/tolgee-platform/commit/c74bad6969bb96271467fd08605c951b086096dc)), closes [#2920](https://github.com/tolgee/tolgee-platform/issues/2920) [#2921](https://github.com/tolgee/tolgee-platform/issues/2921)

## [3.101.1](https://github.com/tolgee/tolgee-platform/compare/v3.101.0...v3.101.1) (2025-02-18)


### Bug Fixes

* expired screenshot urls fix ([#2919](https://github.com/tolgee/tolgee-platform/issues/2919)) ([da35f8c](https://github.com/tolgee/tolgee-platform/commit/da35f8c772b3cb053fef9ebb386cc58b84fb5b09))
* Make image expiration longer ([#2918](https://github.com/tolgee/tolgee-platform/issues/2918)) ([532a86c](https://github.com/tolgee/tolgee-platform/commit/532a86c4916f071073820c891f5f6333c7af7a55))

# [3.101.0](https://github.com/tolgee/tolgee-platform/compare/v3.100.0...v3.101.0) (2025-02-17)


### Bug Fixes

* prevent showing "all done" while task translations are loading ([#2914](https://github.com/tolgee/tolgee-platform/issues/2914)) ([212a584](https://github.com/tolgee/tolgee-platform/commit/212a58428b647745b3b4d98d003f19100c8efb8c))


### Features

* support multi-language files in single step import ([#2915](https://github.com/tolgee/tolgee-platform/issues/2915)) ([d10f8ce](https://github.com/tolgee/tolgee-platform/commit/d10f8ce5c327eedcea8244cf928e02fedc304976))

# [3.100.0](https://github.com/tolgee/tolgee-platform/compare/v3.99.2...v3.100.0) (2025-02-13)


### Features

* Apple String Catalog Support ([#2893](https://github.com/tolgee/tolgee-platform/issues/2893)) ([6f6217d](https://github.com/tolgee/tolgee-platform/commit/6f6217d9702aab2437fd2160ce8fc54f9cc5cadb))

## [3.99.2](https://github.com/tolgee/tolgee-platform/compare/v3.99.1...v3.99.2) (2025-02-11)


### Bug Fixes

* Lighter colors in the project dashboard ([#2906](https://github.com/tolgee/tolgee-platform/issues/2906)) ([cf22e04](https://github.com/tolgee/tolgee-platform/commit/cf22e04779ad9f9e9361842dcc36375601376747))

## [3.99.1](https://github.com/tolgee/tolgee-platform/compare/v3.99.0...v3.99.1) (2025-02-11)


### Bug Fixes

* Project slug issues ([#2898](https://github.com/tolgee/tolgee-platform/issues/2898)) ([9f164ed](https://github.com/tolgee/tolgee-platform/commit/9f164ed8d4e3c2e484a0854cbf55f7edfdbea4bf))

# [3.99.0](https://github.com/tolgee/tolgee-platform/compare/v3.98.1...v3.99.0) (2025-02-07)


### Bug Fixes

* Setting translation value for deleted language ([#2899](https://github.com/tolgee/tolgee-platform/issues/2899)) ([b70ed72](https://github.com/tolgee/tolgee-platform/commit/b70ed721457246317bf7284ad6df9253996550da))


### Features

* Allow switching to SSO provider ([#2883](https://github.com/tolgee/tolgee-platform/issues/2883)) ([227be09](https://github.com/tolgee/tolgee-platform/commit/227be09d96c254000c07ecf18e5abb273de9d7a5)), closes [#2619](https://github.com/tolgee/tolgee-platform/issues/2619)

## [3.98.1](https://github.com/tolgee/tolgee-platform/compare/v3.98.0...v3.98.1) (2025-02-07)


### Bug Fixes

* OpenApi docs for exporting endpoints ([#2896](https://github.com/tolgee/tolgee-platform/issues/2896)) ([153ff4c](https://github.com/tolgee/tolgee-platform/commit/153ff4cb3b8702f4ed7bad675563bf5fa8fc791f)), closes [#2871](https://github.com/tolgee/tolgee-platform/issues/2871)

# [3.98.0](https://github.com/tolgee/tolgee-platform/compare/v3.97.0...v3.98.0) (2025-02-06)


### Features

* closable notifications ([#2895](https://github.com/tolgee/tolgee-platform/issues/2895)) ([018d630](https://github.com/tolgee/tolgee-platform/commit/018d6307743f1d46abb7046175650c59deb7c7ed))

# [3.97.0](https://github.com/tolgee/tolgee-platform/compare/v3.96.5...v3.97.0) (2025-02-01)


### Features

* Revert "REVIEWED" to "TRANSLATED" when text changes ([#2807](https://github.com/tolgee/tolgee-platform/issues/2807)) ([6e5dc98](https://github.com/tolgee/tolgee-platform/commit/6e5dc98b040c5607d4e9f27935ae0abbc808f31d))

## [3.96.5](https://github.com/tolgee/tolgee-platform/compare/v3.96.4...v3.96.5) (2025-01-28)


### Bug Fixes

* incorrect height calculation ([#2878](https://github.com/tolgee/tolgee-platform/issues/2878)) ([2853f63](https://github.com/tolgee/tolgee-platform/commit/2853f6391664e62773a39dbff6caa83ac569a6b2))

## [3.96.4](https://github.com/tolgee/tolgee-platform/compare/v3.96.3...v3.96.4) (2025-01-28)


### Bug Fixes

* situation when screenshot loading fails ([#2876](https://github.com/tolgee/tolgee-platform/issues/2876)) ([5c8f153](https://github.com/tolgee/tolgee-platform/commit/5c8f153e03d3e638fb9ac6db925cf2ed63169608))

## [3.96.3](https://github.com/tolgee/tolgee-platform/compare/v3.96.2...v3.96.3) (2025-01-27)


### Bug Fixes

* Reset password callback from frontend URL ([#2872](https://github.com/tolgee/tolgee-platform/issues/2872)) ([1e99ce2](https://github.com/tolgee/tolgee-platform/commit/1e99ce27f08a8a90e24f11a47180cea727763935))

## [3.96.2](https://github.com/tolgee/tolgee-platform/compare/v3.96.1...v3.96.2) (2025-01-27)


### Bug Fixes

* nicer screenshot details ([#2873](https://github.com/tolgee/tolgee-platform/issues/2873)) ([53c2a9a](https://github.com/tolgee/tolgee-platform/commit/53c2a9a53b44cfc415793d12ee371ea9ccdfc6e6))

## [3.96.1](https://github.com/tolgee/tolgee-platform/compare/v3.96.0...v3.96.1) (2025-01-23)


### Bug Fixes

* make screenshots without width and height work ([#2863](https://github.com/tolgee/tolgee-platform/issues/2863)) ([f207a0d](https://github.com/tolgee/tolgee-platform/commit/f207a0dc3f834ff1b2c3799f59d68ca4c1b94649))
* resize observer throwing errors into console ([#2866](https://github.com/tolgee/tolgee-platform/issues/2866)) ([22fe4c6](https://github.com/tolgee/tolgee-platform/commit/22fe4c6ef94c7d7f0c9050d06942f2dedbc9cad4))

# [3.96.0](https://github.com/tolgee/tolgee-platform/compare/v3.95.0...v3.96.0) (2025-01-22)


### Features

* new screenshots view ([#2846](https://github.com/tolgee/tolgee-platform/issues/2846)) ([661ee7e](https://github.com/tolgee/tolgee-platform/commit/661ee7e6fb8565dfc475bdcf6920fd50b6be5f45))

# [3.95.0](https://github.com/tolgee/tolgee-platform/compare/v3.94.2...v3.95.0) (2025-01-22)


### Features

* re-enable and update python message format ([#2855](https://github.com/tolgee/tolgee-platform/issues/2855)) ([b322ece](https://github.com/tolgee/tolgee-platform/commit/b322ecebb6ef2699eeb726af0eba0e3b97fc37ce))

## [3.94.2](https://github.com/tolgee/tolgee-platform/compare/v3.94.1...v3.94.2) (2025-01-17)


### Bug Fixes

* Add chinese dialects for deepl ([#2853](https://github.com/tolgee/tolgee-platform/issues/2853)) ([f26d092](https://github.com/tolgee/tolgee-platform/commit/f26d092fa6395e86d24173edac4c46c9a50982c3))

## [3.94.1](https://github.com/tolgee/tolgee-platform/compare/v3.94.0...v3.94.1) (2025-01-16)


### Bug Fixes

* workaround hibernate bug when saving code references during single step import ([#2852](https://github.com/tolgee/tolgee-platform/issues/2852)) ([f3bd672](https://github.com/tolgee/tolgee-platform/commit/f3bd6722728b029cff87c6b567b2166e2545b613))

# [3.94.0](https://github.com/tolgee/tolgee-platform/compare/v3.93.3...v3.94.0) (2025-01-15)


### Features

* xlsx import and export ([#2829](https://github.com/tolgee/tolgee-platform/issues/2829)) ([f8cddb6](https://github.com/tolgee/tolgee-platform/commit/f8cddb61261459abc40e5ff404c4558db07de260)), closes [#2555](https://github.com/tolgee/tolgee-platform/issues/2555)

## [3.93.3](https://github.com/tolgee/tolgee-platform/compare/v3.93.2...v3.93.3) (2025-01-15)


### Bug Fixes

* schema not updated on FE ([#2844](https://github.com/tolgee/tolgee-platform/issues/2844)) ([520ff07](https://github.com/tolgee/tolgee-platform/commit/520ff0763ea12eec33f81840242ef8eea25bd7bd))

## [3.93.2](https://github.com/tolgee/tolgee-platform/compare/v3.93.1...v3.93.2) (2025-01-15)


### Bug Fixes

* save code references before key metas to workaround hibernate bug ([#2837](https://github.com/tolgee/tolgee-platform/issues/2837)) ([af8b1b1](https://github.com/tolgee/tolgee-platform/commit/af8b1b1b995bc0bc3d6aebf1bd2ea46a42dde2a9)), closes [tolgee-cli#97](https://github.com/tolgee-cli/issues/97)

## [3.93.1](https://github.com/tolgee/tolgee-platform/compare/v3.93.0...v3.93.1) (2025-01-14)


### Bug Fixes

* use figma contrast colors ([#2841](https://github.com/tolgee/tolgee-platform/issues/2841)) ([38df038](https://github.com/tolgee/tolgee-platform/commit/38df03803b286fd0ca77e4a054ddbac17278648f))

# [3.93.0](https://github.com/tolgee/tolgee-platform/compare/v3.92.7...v3.93.0) (2025-01-14)


### Features

* tasks and order-translations improvements ([#2822](https://github.com/tolgee/tolgee-platform/issues/2822)) ([c4505f4](https://github.com/tolgee/tolgee-platform/commit/c4505f4e613da555446d002e940ea571ddf591a0))

## [3.92.7](https://github.com/tolgee/tolgee-platform/compare/v3.92.6...v3.92.7) (2025-01-14)


### Bug Fixes

* Proper unsubscribing from websockets ([#2838](https://github.com/tolgee/tolgee-platform/issues/2838)) ([55ee489](https://github.com/tolgee/tolgee-platform/commit/55ee4898e40fe0e4dee1da78b32f123d98f46fba))

## [3.92.6](https://github.com/tolgee/tolgee-platform/compare/v3.92.5...v3.92.6) (2025-01-14)


### Bug Fixes

* correctly handle plurals for languages with single plural form ([#2820](https://github.com/tolgee/tolgee-platform/issues/2820)) ([05653dc](https://github.com/tolgee/tolgee-platform/commit/05653dcedafb3df61cc3ab3772c53e98ece1240d))

## [3.92.5](https://github.com/tolgee/tolgee-platform/compare/v3.92.4...v3.92.5) (2025-01-13)


### Bug Fixes

* Fixed multiple subscribed websockets ([#2834](https://github.com/tolgee/tolgee-platform/issues/2834)) ([9c123c5](https://github.com/tolgee/tolgee-platform/commit/9c123c5f40d14660a4904944accad4f28371859e))

## [3.92.4](https://github.com/tolgee/tolgee-platform/compare/v3.92.3...v3.92.4) (2025-01-13)


### Bug Fixes

* show out of credits error at machine translations and batch operations ([#2830](https://github.com/tolgee/tolgee-platform/issues/2830)) ([0eb095d](https://github.com/tolgee/tolgee-platform/commit/0eb095dd710054be4055063e8960a3e51c1ae5cc))

## [3.92.3](https://github.com/tolgee/tolgee-platform/compare/v3.92.2...v3.92.3) (2025-01-10)


### Bug Fixes

* move notifications to top-right corner ([#2814](https://github.com/tolgee/tolgee-platform/issues/2814)) ([fd687fe](https://github.com/tolgee/tolgee-platform/commit/fd687fe7bc99473f42d232c70f16f3ad3d1827b4))

## [3.92.2](https://github.com/tolgee/tolgee-platform/compare/v3.92.1...v3.92.2) (2025-01-09)


### Bug Fixes

* Telemetry blocks startup when offline ([#2794](https://github.com/tolgee/tolgee-platform/issues/2794)) ([3228b35](https://github.com/tolgee/tolgee-platform/commit/3228b354c0344080635f2908e190856247fdbf4e))

## [3.92.1](https://github.com/tolgee/tolgee-platform/compare/v3.92.0...v3.92.1) (2025-01-08)


### Bug Fixes

* Apple m4 CPU issue + simplify Dockerfile ([#2812](https://github.com/tolgee/tolgee-platform/issues/2812)) ([4a5ee7c](https://github.com/tolgee/tolgee-platform/commit/4a5ee7ce11d73603cfdf4d917b1be2c9bb150d96))

# [3.92.0](https://github.com/tolgee/tolgee-platform/compare/v3.91.0...v3.92.0) (2025-01-08)


### Features

* import and export in dotnet resx format ([#2803](https://github.com/tolgee/tolgee-platform/issues/2803)) ([c414b29](https://github.com/tolgee/tolgee-platform/commit/c414b293a9f1d6f87152e19652382f943cf48440))

# [3.91.0](https://github.com/tolgee/tolgee-platform/compare/v3.90.2...v3.91.0) (2025-01-07)


### Features

* Authenticate user paths for websockets ([#2809](https://github.com/tolgee/tolgee-platform/issues/2809)) ([df85f38](https://github.com/tolgee/tolgee-platform/commit/df85f3899292f440917781799d1c0d750653f031))

## [3.90.2](https://github.com/tolgee/tolgee-platform/compare/v3.90.1...v3.90.2) (2025-01-06)


### Bug Fixes

* Update QuickStart state when preferred organization changes ([#2806](https://github.com/tolgee/tolgee-platform/issues/2806)) ([0413889](https://github.com/tolgee/tolgee-platform/commit/04138892524f3d6f0022d7baea4aff9dbc33670a))

## [3.90.1](https://github.com/tolgee/tolgee-platform/compare/v3.90.0...v3.90.1) (2025-01-06)


### Bug Fixes

* group checkbox slightly off ([#2808](https://github.com/tolgee/tolgee-platform/issues/2808)) ([0d6cfd8](https://github.com/tolgee/tolgee-platform/commit/0d6cfd8e9fc354c65f4277681074334ec90c5950))

# [3.90.0](https://github.com/tolgee/tolgee-platform/compare/v3.89.0...v3.90.0) (2025-01-06)


### Features

* accept invitation improved ([#2800](https://github.com/tolgee/tolgee-platform/issues/2800)) ([8f65990](https://github.com/tolgee/tolgee-platform/commit/8f659908d93098869eed3f287c1232249292b872)), closes [#1567](https://github.com/tolgee/tolgee-platform/issues/1567)

# [3.89.0](https://github.com/tolgee/tolgee-platform/compare/v3.88.1...v3.89.0) (2025-01-03)


### Bug Fixes

* use proper base type for flutter parse exceptions ([#2655](https://github.com/tolgee/tolgee-platform/issues/2655)) ([efac14c](https://github.com/tolgee/tolgee-platform/commit/efac14cc401172866d5dadcab656a460996fb9ee))


### Features

* Compose multiplatform strings import & export ([#2649](https://github.com/tolgee/tolgee-platform/issues/2649)) ([07cf4f5](https://github.com/tolgee/tolgee-platform/commit/07cf4f5c419a03cb0dde5130a73c0670bb362820)), closes [#2397](https://github.com/tolgee/tolgee-platform/issues/2397)

## [3.88.1](https://github.com/tolgee/tolgee-platform/compare/v3.88.0...v3.88.1) (2025-01-03)


### Bug Fixes

* vue to vite template in integrations ([#2790](https://github.com/tolgee/tolgee-platform/issues/2790)) ([3e93d30](https://github.com/tolgee/tolgee-platform/commit/3e93d3017ef4ca5fec8bd50f1528c5cf86fa5223))

# [3.88.0](https://github.com/tolgee/tolgee-platform/compare/v3.87.3...v3.88.0) (2024-12-20)


### Features

* Make namespaces opt-in ([#2786](https://github.com/tolgee/tolgee-platform/issues/2786)) ([0cdb095](https://github.com/tolgee/tolgee-platform/commit/0cdb0951d994268c62075395bf6b059a261d7c25)), closes [#2594](https://github.com/tolgee/tolgee-platform/issues/2594)

## [3.87.3](https://github.com/tolgee/tolgee-platform/compare/v3.87.2...v3.87.3) (2024-12-19)


### Bug Fixes

* BigMeta (context) storing -> reduce the amount of stored data ([#2780](https://github.com/tolgee/tolgee-platform/issues/2780)) ([f22421c](https://github.com/tolgee/tolgee-platform/commit/f22421c0dcafd2862d6810f4c90705f4a6451b98))

## [3.87.2](https://github.com/tolgee/tolgee-platform/compare/v3.87.1...v3.87.2) (2024-12-18)


### Bug Fixes

* enabledFeatures on self-hosted instances & Sentry false positives ([#2787](https://github.com/tolgee/tolgee-platform/issues/2787)) ([9be6420](https://github.com/tolgee/tolgee-platform/commit/9be6420e434e7424c55ff71e85da19c19f3e6408))

## [3.87.1](https://github.com/tolgee/tolgee-platform/compare/v3.87.0...v3.87.1) (2024-12-17)


### Bug Fixes

* display non-commercial license on self-hosted  ([#2783](https://github.com/tolgee/tolgee-platform/issues/2783)) ([54c6019](https://github.com/tolgee/tolgee-platform/commit/54c60191964e6e4c94235681c2d83a3bb4dab402))

# [3.87.0](https://github.com/tolgee/tolgee-platform/compare/v3.86.3...v3.87.0) (2024-12-16)


### Features

* content delivery view published files ([#2759](https://github.com/tolgee/tolgee-platform/issues/2759)) ([fc4aa1c](https://github.com/tolgee/tolgee-platform/commit/fc4aa1c84b00e4e9943d5b6005748f4704c8b4e2))

## [3.86.3](https://github.com/tolgee/tolgee-platform/compare/v3.86.2...v3.86.3) (2024-12-14)


### Bug Fixes

* android xml export - name normalization - consistently replace unsupported characters with single underscore ([#2779](https://github.com/tolgee/tolgee-platform/issues/2779)) ([da9bfad](https://github.com/tolgee/tolgee-platform/commit/da9bfad1e857e1749d1c4da8a24f3a803217c46d))

## [3.86.2](https://github.com/tolgee/tolgee-platform/compare/v3.86.1...v3.86.2) (2024-12-12)


### Bug Fixes

* stuff forgotten in rebase + update enterprise plan ([#2774](https://github.com/tolgee/tolgee-platform/issues/2774)) ([c5b2854](https://github.com/tolgee/tolgee-platform/commit/c5b2854726a68cf79932f62cb559a68b133d26b9))

## [3.86.1](https://github.com/tolgee/tolgee-platform/compare/v3.86.0...v3.86.1) (2024-12-12)


### Bug Fixes

* Make hal+json responses just json ([#2773](https://github.com/tolgee/tolgee-platform/issues/2773)) ([a30c7cd](https://github.com/tolgee/tolgee-platform/commit/a30c7cd6f66b19c85b6d9cdd86f1a47588d9ba8a))

# [3.86.0](https://github.com/tolgee/tolgee-platform/compare/v3.85.1...v3.86.0) (2024-12-11)


### Bug Fixes

* missing query condition when switching ICU conversion for import ([#2767](https://github.com/tolgee/tolgee-platform/issues/2767)) ([88e8ce4](https://github.com/tolgee/tolgee-platform/commit/88e8ce469dd9076c4f275634e9ba6ddd805ab71b))


### Features

* order professional translation ([#2621](https://github.com/tolgee/tolgee-platform/issues/2621)) ([135e60b](https://github.com/tolgee/tolgee-platform/commit/135e60b3e2b57db1cbac46d4fbe0c1c58f163de0))

## [3.85.1](https://github.com/tolgee/tolgee-platform/compare/v3.85.0...v3.85.1) (2024-12-10)


### Bug Fixes

* set default value for new column in sso migrations ([#2765](https://github.com/tolgee/tolgee-platform/issues/2765)) ([46488b7](https://github.com/tolgee/tolgee-platform/commit/46488b7d7179e04ce4f572ab6d4d1aa502f23f2e))

# [3.85.0](https://github.com/tolgee/tolgee-platform/compare/v3.84.3...v3.85.0) (2024-12-10)


### Bug Fixes

* Missing Subscription and Slack in menus ([#2762](https://github.com/tolgee/tolgee-platform/issues/2762)) ([a486807](https://github.com/tolgee/tolgee-platform/commit/a486807b7f3b4c1544a016fd8d32c081f16d4a08))
* plural handling when project icu is disabled for PoMessage + typo in IcuUnescaper name ([#2732](https://github.com/tolgee/tolgee-platform/issues/2732)) ([8e5213a](https://github.com/tolgee/tolgee-platform/commit/8e5213a377244af71c360c9534b27fa2ea0e73d7))


### Features

* SSO (Single Sign-On) support ([#2693](https://github.com/tolgee/tolgee-platform/issues/2693)) ([d78e421](https://github.com/tolgee/tolgee-platform/commit/d78e421fd6cbc96e4e54b679098bb355f3606e12)), closes [#2273](https://github.com/tolgee/tolgee-platform/issues/2273)

## [3.84.3](https://github.com/tolgee/tolgee-platform/compare/v3.84.2...v3.84.3) (2024-12-09)


### Bug Fixes

* Make context (Big Meta) storing faster ([#2746](https://github.com/tolgee/tolgee-platform/issues/2746)) ([c67fdf1](https://github.com/tolgee/tolgee-platform/commit/c67fdf18e0a57143c4f51925581a62b2466cb35d))

## [3.84.2](https://github.com/tolgee/tolgee-platform/compare/v3.84.1...v3.84.2) (2024-12-05)


### Bug Fixes

* csv exporter - use path provider to generate proper structure ([#2753](https://github.com/tolgee/tolgee-platform/issues/2753)) ([89e7d7e](https://github.com/tolgee/tolgee-platform/commit/89e7d7e1e52723856e16646c4d4b3d2fd197c3e5))
* import - create new keys - use cached existing keys ([#2756](https://github.com/tolgee/tolgee-platform/issues/2756)) ([b82d8ab](https://github.com/tolgee/tolgee-platform/commit/b82d8abf128c0bf295464a71c134f67569b51386))

## [3.84.1](https://github.com/tolgee/tolgee-platform/compare/v3.84.0...v3.84.1) (2024-12-04)


### Bug Fixes

* unify badge-like components in activity ([#2754](https://github.com/tolgee/tolgee-platform/issues/2754)) ([5699867](https://github.com/tolgee/tolgee-platform/commit/569986759eea56b94e170aa43e2af64094890be6))

# [3.84.0](https://github.com/tolgee/tolgee-platform/compare/v3.83.4...v3.84.0) (2024-12-04)


### Features

* non-commercial licences indication ([#2748](https://github.com/tolgee/tolgee-platform/issues/2748)) ([2099a08](https://github.com/tolgee/tolgee-platform/commit/2099a08ecf8f9fdc673db30853a9af2e8786ff23))

## [3.83.4](https://github.com/tolgee/tolgee-platform/compare/v3.83.3...v3.83.4) (2024-12-03)


### Bug Fixes

* avoid escaping hash characters outside of plurals ([#2731](https://github.com/tolgee/tolgee-platform/issues/2731)) ([07a3a10](https://github.com/tolgee/tolgee-platform/commit/07a3a10569eb5482d45d0220f74f646b51014950))
* help menu shortcuts ([#2740](https://github.com/tolgee/tolgee-platform/issues/2740)) ([a9d7ac3](https://github.com/tolgee/tolgee-platform/commit/a9d7ac35026967e5c56aa43eefe05ee95d916d3f))

## [3.83.3](https://github.com/tolgee/tolgee-platform/compare/v3.83.2...v3.83.3) (2024-11-29)


### Bug Fixes

* use file name instead of whole path for language guess ([#2734](https://github.com/tolgee/tolgee-platform/issues/2734)) ([961812b](https://github.com/tolgee/tolgee-platform/commit/961812bad0ac2bfa3cb31dc38ffcf94d06e31231))

## [3.83.2](https://github.com/tolgee/tolgee-platform/compare/v3.83.1...v3.83.2) (2024-11-28)


### Bug Fixes

* Prevent ConcurrentModificationException in InterceptedEventsManager ([#2720](https://github.com/tolgee/tolgee-platform/issues/2720)) ([b1f9022](https://github.com/tolgee/tolgee-platform/commit/b1f90229bd97fe61f512e088e2b52bfc938ea96e))
* Prevent indexing of the app ([8b21d30](https://github.com/tolgee/tolgee-platform/commit/8b21d303322aba59ce6d2f45068119aa45af50b7))
* Rate limit reset password requests ([#2724](https://github.com/tolgee/tolgee-platform/issues/2724)) ([64cabae](https://github.com/tolgee/tolgee-platform/commit/64cabae54ba085fec44c410965cab7c76d62749d))

## [3.83.1](https://github.com/tolgee/tolgee-platform/compare/v3.83.0...v3.83.1) (2024-11-23)


### Bug Fixes

* Update netty to 4.1.115.Final ([#2705](https://github.com/tolgee/tolgee-platform/issues/2705)) ([76bae8d](https://github.com/tolgee/tolgee-platform/commit/76bae8ddf2cec71e155ccce0bd1cc4fbd2673290))

# [3.83.0](https://github.com/tolgee/tolgee-platform/compare/v3.82.6...v3.83.0) (2024-11-22)


### Features

* select multiple keys with holding shift key ([#2712](https://github.com/tolgee/tolgee-platform/issues/2712)) ([0079d36](https://github.com/tolgee/tolgee-platform/commit/0079d36164b903a36c7abc331648cbc02c14f753)), closes [#2713](https://github.com/tolgee/tolgee-platform/issues/2713)

## [3.82.6](https://github.com/tolgee/tolgee-platform/compare/v3.82.5...v3.82.6) (2024-11-22)


### Bug Fixes

* CLI integration command ([#2714](https://github.com/tolgee/tolgee-platform/issues/2714)) ([0019637](https://github.com/tolgee/tolgee-platform/commit/00196372c0bc075fd8e4a49904f418d35be283fd))

## [3.82.5](https://github.com/tolgee/tolgee-platform/compare/v3.82.4...v3.82.5) (2024-11-22)


### Bug Fixes

* exlcude batch jobs from global loading ([#2711](https://github.com/tolgee/tolgee-platform/issues/2711)) ([016e505](https://github.com/tolgee/tolgee-platform/commit/016e505835425c5f900f6b3a4a75dd04534d86f3))

## [3.82.4](https://github.com/tolgee/tolgee-platform/compare/v3.82.3...v3.82.4) (2024-11-21)


### Bug Fixes

* allow formality to be set globally ([#2698](https://github.com/tolgee/tolgee-platform/issues/2698)) ([9b87e2f](https://github.com/tolgee/tolgee-platform/commit/9b87e2f96b26433abcf035d1697aedd966ecd24d)), closes [#1994](https://github.com/tolgee/tolgee-platform/issues/1994)

## [3.82.3](https://github.com/tolgee/tolgee-platform/compare/v3.82.2...v3.82.3) (2024-11-19)


### Bug Fixes

* Absolute address for pricing link ([#2702](https://github.com/tolgee/tolgee-platform/issues/2702)) ([bfa972b](https://github.com/tolgee/tolgee-platform/commit/bfa972bbb435adb3d985a14c51e5dbb7dfcfe9e4)), closes [tolgee/documentation#757](https://github.com/tolgee/documentation/issues/757)

## [3.82.2](https://github.com/tolgee/tolgee-platform/compare/v3.82.1...v3.82.2) (2024-11-18)


### Bug Fixes

* update signup form ([#2678](https://github.com/tolgee/tolgee-platform/issues/2678)) ([74c142c](https://github.com/tolgee/tolgee-platform/commit/74c142c6c457e3fbc4f4aab8bbe6cfd5c6dbf956))

## [3.82.1](https://github.com/tolgee/tolgee-platform/compare/v3.82.0...v3.82.1) (2024-11-18)


### Bug Fixes

* double chars unicode characters breaking placeholders ([#2700](https://github.com/tolgee/tolgee-platform/issues/2700)) ([b866644](https://github.com/tolgee/tolgee-platform/commit/b86664488c4c97235c62aaf85887154dc9d012aa))

# [3.82.0](https://github.com/tolgee/tolgee-platform/compare/v3.81.4...v3.82.0) (2024-11-15)


### Features

* Provide filtering by key tags when getting all translations ([#2660](https://github.com/tolgee/tolgee-platform/issues/2660)) ([ff1344c](https://github.com/tolgee/tolgee-platform/commit/ff1344cb00d702d570c9c43932f95d681cca681c)), closes [#2453](https://github.com/tolgee/tolgee-platform/issues/2453)

## [3.81.4](https://github.com/tolgee/tolgee-platform/compare/v3.81.3...v3.81.4) (2024-11-15)


### Bug Fixes

* dashboard translations ([#2697](https://github.com/tolgee/tolgee-platform/issues/2697)) ([88e8465](https://github.com/tolgee/tolgee-platform/commit/88e846582a557bdf01ab1c3424f39468810b16b6))
* Healthcheck of docker image ([#2694](https://github.com/tolgee/tolgee-platform/issues/2694)) ([c21575f](https://github.com/tolgee/tolgee-platform/commit/c21575fc6634b3c192cadb6adf55993d87f85292)), closes [#2676](https://github.com/tolgee/tolgee-platform/issues/2676) [#2675](https://github.com/tolgee/tolgee-platform/issues/2675)

## [3.81.3](https://github.com/tolgee/tolgee-platform/compare/v3.81.2...v3.81.3) (2024-11-14)


### Bug Fixes

* projects-with-stats response for single language ([#2695](https://github.com/tolgee/tolgee-platform/issues/2695)) ([961c197](https://github.com/tolgee/tolgee-platform/commit/961c19757ad9ea11108f2424989687baacbefcc6))

## [3.81.2](https://github.com/tolgee/tolgee-platform/compare/v3.81.1...v3.81.2) (2024-11-12)


### Bug Fixes

* remove redundant isContentDeliveryEnabled function from PublicConfigurationDTO ([#2689](https://github.com/tolgee/tolgee-platform/issues/2689)) ([6ddba66](https://github.com/tolgee/tolgee-platform/commit/6ddba66d06bcf6ee58554abef07e15fa8e88334b))

## [3.81.1](https://github.com/tolgee/tolgee-platform/compare/v3.81.0...v3.81.1) (2024-11-11)


### Bug Fixes

* Content delivery configured check & docs ([#2481](https://github.com/tolgee/tolgee-platform/issues/2481)) ([5a94758](https://github.com/tolgee/tolgee-platform/commit/5a947586b74783c497bc80438d6fffa686fb1b2a))

# [3.81.0](https://github.com/tolgee/tolgee-platform/compare/v3.80.6...v3.81.0) (2024-11-05)


### Features

* Add endpoint returning all project keys with disabled languages ([#2666](https://github.com/tolgee/tolgee-platform/issues/2666)) ([d48333f](https://github.com/tolgee/tolgee-platform/commit/d48333f46d203021021c6f51cd5d84a3286854e1))

## [3.80.6](https://github.com/tolgee/tolgee-platform/compare/v3.80.5...v3.80.6) (2024-10-30)


### Bug Fixes

* task possible assignees ([#2644](https://github.com/tolgee/tolgee-platform/issues/2644)) ([89b0000](https://github.com/tolgee/tolgee-platform/commit/89b00009b83128d4ea4edb39d6cee57e88fd8654))

## [3.80.5](https://github.com/tolgee/tolgee-platform/compare/v3.80.4...v3.80.5) (2024-10-29)


### Bug Fixes

* Avoid requesting super auth when authentication is disabled ([#2630](https://github.com/tolgee/tolgee-platform/issues/2630)) ([3f7919a](https://github.com/tolgee/tolgee-platform/commit/3f7919ad89b69801370344439e6d1009c57c21b7))
* Respect project.icuPlaceholders in singleStepImport ([#2629](https://github.com/tolgee/tolgee-platform/issues/2629)) ([5e2b72a](https://github.com/tolgee/tolgee-platform/commit/5e2b72ac5bd07a878b9eedc0989277e66d5e0244)), closes [#2574](https://github.com/tolgee/tolgee-platform/issues/2574)

## [3.80.4](https://github.com/tolgee/tolgee-platform/compare/v3.80.3...v3.80.4) (2024-10-24)


### Bug Fixes

* use less grid (safari performance) ([#2618](https://github.com/tolgee/tolgee-platform/issues/2618)) ([eb35e76](https://github.com/tolgee/tolgee-platform/commit/eb35e766a6d9bec390164ea1c12b2946f120165b))

## [3.80.3](https://github.com/tolgee/tolgee-platform/compare/v3.80.2...v3.80.3) (2024-10-22)


### Bug Fixes

* add missing indexes for FKs (second part) ([#2613](https://github.com/tolgee/tolgee-platform/issues/2613)) ([1158f79](https://github.com/tolgee/tolgee-platform/commit/1158f79f78d4ad1acd25c04c2431ca0d071c54ff))

## [3.80.2](https://github.com/tolgee/tolgee-platform/compare/v3.80.1...v3.80.2) (2024-10-21)


### Bug Fixes

* Import -> Collisions between files handling ([#2612](https://github.com/tolgee/tolgee-platform/issues/2612)) ([8f085a6](https://github.com/tolgee/tolgee-platform/commit/8f085a67ccd96ce7ec6657490dfa2580118dac9b))

## [3.80.1](https://github.com/tolgee/tolgee-platform/compare/v3.80.0...v3.80.1) (2024-10-18)


### Bug Fixes

* avoid sub-queries when searching for data to be deleted ([#2606](https://github.com/tolgee/tolgee-platform/issues/2606)) ([c1eaf91](https://github.com/tolgee/tolgee-platform/commit/c1eaf91b6bbbfb342dec01448612858c72868ec9))

# [3.80.0](https://github.com/tolgee/tolgee-platform/compare/v3.79.2...v3.80.0) (2024-10-18)


### Bug Fixes

* incorrect hint icon size ([#2601](https://github.com/tolgee/tolgee-platform/issues/2601)) ([8bf8bd6](https://github.com/tolgee/tolgee-platform/commit/8bf8bd62ed4ab788874c756392ea4b8df8db7011))


### Features

* import resolvable force override ([#2599](https://github.com/tolgee/tolgee-platform/issues/2599)) ([6f402d6](https://github.com/tolgee/tolgee-platform/commit/6f402d63a50b37b9fe39e5d8ce15527a21536e3e))

## [3.79.2](https://github.com/tolgee/tolgee-platform/compare/v3.79.1...v3.79.2) (2024-10-17)


### Bug Fixes

* add missing indexes for FKs (first part) ([#2600](https://github.com/tolgee/tolgee-platform/issues/2600)) ([a49331e](https://github.com/tolgee/tolgee-platform/commit/a49331e70b71c1eb16557f7c53ae73e1a892ff0f))

## [3.79.1](https://github.com/tolgee/tolgee-platform/compare/v3.79.0...v3.79.1) (2024-10-14)


### Bug Fixes

* Add Arabic support for DeepL ([#2593](https://github.com/tolgee/tolgee-platform/issues/2593)) ([01d58d1](https://github.com/tolgee/tolgee-platform/commit/01d58d14563ba8a96133947975be0328973b1feb))

# [3.79.0](https://github.com/tolgee/tolgee-platform/compare/v3.78.4...v3.79.0) (2024-10-14)


### Bug Fixes

* Update redisson to 3.27.0 ([#2592](https://github.com/tolgee/tolgee-platform/issues/2592)) ([24773bf](https://github.com/tolgee/tolgee-platform/commit/24773bf47f14699a4360bf3032295c47ccd7d5c5))


### Features

* export and import comments as description for Android XML ([#2560](https://github.com/tolgee/tolgee-platform/issues/2560)) ([a4cb047](https://github.com/tolgee/tolgee-platform/commit/a4cb04798aee483656b8cff685d81adfa89f5f20)), closes [#2472](https://github.com/tolgee/tolgee-platform/issues/2472) [#2391](https://github.com/tolgee/tolgee-platform/issues/2391) [#2464](https://github.com/tolgee/tolgee-platform/issues/2464)

## [3.78.4](https://github.com/tolgee/tolgee-platform/compare/v3.78.3...v3.78.4) (2024-10-14)


### Bug Fixes

* Ignore sort for key search or it throws 500 ([#2583](https://github.com/tolgee/tolgee-platform/issues/2583)) ([3119354](https://github.com/tolgee/tolgee-platform/commit/3119354f01e4f2016ca0aa13ff5d74e1fb02a6d2))

## [3.78.3](https://github.com/tolgee/tolgee-platform/compare/v3.78.2...v3.78.3) (2024-10-11)


### Bug Fixes

* disable test report for pull requests from external repositories ([#2552](https://github.com/tolgee/tolgee-platform/issues/2552)) ([5ed52e0](https://github.com/tolgee/tolgee-platform/commit/5ed52e0c5d6fdbb978433cea66c89feaf01ebef4)), closes [#2466](https://github.com/tolgee/tolgee-platform/issues/2466)
* only show api keys from non-deleted projects ([#2578](https://github.com/tolgee/tolgee-platform/issues/2578)) ([ae0cfa5](https://github.com/tolgee/tolgee-platform/commit/ae0cfa52dbad19cbd3401869c4b44b7cadcb366e)), closes [#2571](https://github.com/tolgee/tolgee-platform/issues/2571)

## [3.78.2](https://github.com/tolgee/tolgee-platform/compare/v3.78.1...v3.78.2) (2024-10-10)


### Bug Fixes

* index of export entries ([#2558](https://github.com/tolgee/tolgee-platform/issues/2558)) ([017a594](https://github.com/tolgee/tolgee-platform/commit/017a594b141504f3dad9b33d5ceda8cd2d4013b6))
* revert activity diffs as functions not components ([8bed91a](https://github.com/tolgee/tolgee-platform/commit/8bed91aab24ef3a421c143d1003292c1fd429fb1))

## [3.78.1](https://github.com/tolgee/tolgee-platform/compare/v3.78.0...v3.78.1) (2024-10-10)


### Bug Fixes

* task preview key count ([#2556](https://github.com/tolgee/tolgee-platform/issues/2556)) ([720f191](https://github.com/tolgee/tolgee-platform/commit/720f19120ae34af3d389c1fe5955aedb6ff35ce3))

# [3.78.0](https://github.com/tolgee/tolgee-platform/compare/v3.77.0...v3.78.0) (2024-10-09)


### Features

* allow import and export CSV ([#2475](https://github.com/tolgee/tolgee-platform/issues/2475)) ([f1782c9](https://github.com/tolgee/tolgee-platform/commit/f1782c914a70d5df39e144ce41fcdcd7b750bc9a)), closes [#2444](https://github.com/tolgee/tolgee-platform/issues/2444)

# [3.77.0](https://github.com/tolgee/tolgee-platform/compare/v3.76.0...v3.77.0) (2024-10-09)


### Features

* tasks feature + new icons ([#2401](https://github.com/tolgee/tolgee-platform/issues/2401)) ([3976471](https://github.com/tolgee/tolgee-platform/commit/3976471820a04bc407efb7cb2e16b7b10d9ca4ca))

# [3.76.0](https://github.com/tolgee/tolgee-platform/compare/v3.75.1...v3.76.0) (2024-10-09)


### Features

* Add Plausible to the app ([#2550](https://github.com/tolgee/tolgee-platform/issues/2550)) ([23f9348](https://github.com/tolgee/tolgee-platform/commit/23f93481f6c701f9d541203aa4b15017cdf034c3))

## [3.75.1](https://github.com/tolgee/tolgee-platform/compare/v3.75.0...v3.75.1) (2024-10-07)


### Bug Fixes

* **Readme:** update broken link for Hacktobefest2024.md file in READM… ([#2512](https://github.com/tolgee/tolgee-platform/issues/2512)) ([820a558](https://github.com/tolgee/tolgee-platform/commit/820a5585b7b6c278a1c34e40ba9b9b0fb16d97fb))
* xml export idempotence ([#2502](https://github.com/tolgee/tolgee-platform/issues/2502)) ([b6cecb4](https://github.com/tolgee/tolgee-platform/commit/b6cecb433a577eedf92e599bae2144d04adbc5fe)), closes [#2474](https://github.com/tolgee/tolgee-platform/issues/2474)

# [3.75.0](https://github.com/tolgee/tolgee-platform/compare/v3.74.5...v3.75.0) (2024-10-01)


### Features

* import and export support for i18next ([#2463](https://github.com/tolgee/tolgee-platform/issues/2463)) ([8c36fbf](https://github.com/tolgee/tolgee-platform/commit/8c36fbf285cc8484cd2c0f3f7f54e4136ff15f79))

## [3.74.5](https://github.com/tolgee/tolgee-platform/compare/v3.74.4...v3.74.5) (2024-10-01)


### Bug Fixes

* activity label zero keys ([#2433](https://github.com/tolgee/tolgee-platform/issues/2433)) ([0be81c6](https://github.com/tolgee/tolgee-platform/commit/0be81c67bf44e85aca3dd72a0af1ec857700df06))

## [3.74.4](https://github.com/tolgee/tolgee-platform/compare/v3.74.3...v3.74.4) (2024-09-27)


### Bug Fixes

* Fix message format conversions ([#2490](https://github.com/tolgee/tolgee-platform/issues/2490)) ([5ce2459](https://github.com/tolgee/tolgee-platform/commit/5ce2459ee1f520b99ae1f6c2f0c356e91c8a898a))

## [3.74.3](https://github.com/tolgee/tolgee-platform/compare/v3.74.2...v3.74.3) (2024-09-25)


### Bug Fixes

* Update vulnerable dependencies ([#2486](https://github.com/tolgee/tolgee-platform/issues/2486)) ([8b85593](https://github.com/tolgee/tolgee-platform/commit/8b85593cdb122096ce427a7035d1a75fc301a4f7))

## [3.74.2](https://github.com/tolgee/tolgee-platform/compare/v3.74.1...v3.74.2) (2024-09-24)


### Bug Fixes

* Resolvable import timing out ([#2484](https://github.com/tolgee/tolgee-platform/issues/2484)) ([a4e5c05](https://github.com/tolgee/tolgee-platform/commit/a4e5c05436be32f64ef08462fc5a9199d1c9523e))

## [3.74.1](https://github.com/tolgee/tolgee-platform/compare/v3.74.0...v3.74.1) (2024-09-23)


### Bug Fixes

* No static resource found error handling ([#2479](https://github.com/tolgee/tolgee-platform/issues/2479)) ([cadcfa4](https://github.com/tolgee/tolgee-platform/commit/cadcfa442c687dcc49b4e3dddb0030fdfde1cfef))
* Set outdated flag in resolvable import ([#2442](https://github.com/tolgee/tolgee-platform/issues/2442)) ([d6971d2](https://github.com/tolgee/tolgee-platform/commit/d6971d2c52a4ed532ac747035549c3f218b7b365))

# [3.74.0](https://github.com/tolgee/tolgee-platform/compare/v3.73.1...v3.74.0) (2024-09-23)


### Features

* Bunny.net cache purging, Origins specification for Cloudflare ([#2471](https://github.com/tolgee/tolgee-platform/issues/2471)) ([ac048ac](https://github.com/tolgee/tolgee-platform/commit/ac048ac6c85239009a506b12beebf2a46956d66d))

## [3.73.1](https://github.com/tolgee/tolgee-platform/compare/v3.73.0...v3.73.1) (2024-09-20)


### Bug Fixes

* Add metrics for big meta storing ([#2476](https://github.com/tolgee/tolgee-platform/issues/2476)) ([bbb2feb](https://github.com/tolgee/tolgee-platform/commit/bbb2feb45fda97a49a2bfc2add11ccdcba5c68bb))

# [3.73.0](https://github.com/tolgee/tolgee-platform/compare/v3.72.0...v3.73.0) (2024-09-18)


### Bug Fixes

* posthog record only when user is logged in ([#2470](https://github.com/tolgee/tolgee-platform/issues/2470)) ([e3e35cf](https://github.com/tolgee/tolgee-platform/commit/e3e35cfe1a5a39718eac79684b7818acc40fb902))


### Features

* more common json formatting ([#2432](https://github.com/tolgee/tolgee-platform/issues/2432)) ([bef8218](https://github.com/tolgee/tolgee-platform/commit/bef82184e52c6c0d7c5b243e1f2156f69a839184))

# [3.72.0](https://github.com/tolgee/tolgee-platform/compare/v3.71.7...v3.72.0) (2024-09-12)


### Features

* Enable Cloudflare cache purging ([#2461](https://github.com/tolgee/tolgee-platform/issues/2461)) ([bcb7ec8](https://github.com/tolgee/tolgee-platform/commit/bcb7ec845dd8ece0bbae214944ea2bcbdf640d79))

## [3.71.7](https://github.com/tolgee/tolgee-platform/compare/v3.71.6...v3.71.7) (2024-09-12)


### Bug Fixes

* Billing fixes ([#2460](https://github.com/tolgee/tolgee-platform/issues/2460)) ([2086657](https://github.com/tolgee/tolgee-platform/commit/2086657ca36fbce93e69aa21dbb0b118226abd96))

## [3.71.6](https://github.com/tolgee/tolgee-platform/compare/v3.71.5...v3.71.6) (2024-09-11)


### Performance Improvements

* Translation Memory and Tolgee AI Translator suggestion performance ([#2459](https://github.com/tolgee/tolgee-platform/issues/2459)) ([fee2751](https://github.com/tolgee/tolgee-platform/commit/fee2751c6c8eadef6ba650749ed37abb5c4b4242))

## [3.71.5](https://github.com/tolgee/tolgee-platform/compare/v3.71.4...v3.71.5) (2024-09-10)


### Performance Improvements

* Update Spring & Faster Startup and time to test ([#2457](https://github.com/tolgee/tolgee-platform/issues/2457)) ([a8fb3ee](https://github.com/tolgee/tolgee-platform/commit/a8fb3ee0bf53fd6b1cb1a68b5147990cdca7ce9d))

## [3.71.4](https://github.com/tolgee/tolgee-platform/compare/v3.71.3...v3.71.4) (2024-09-04)


### Bug Fixes

* Exact plural forms for basic MT translators ([#2454](https://github.com/tolgee/tolgee-platform/issues/2454)) ([12b3fd6](https://github.com/tolgee/tolgee-platform/commit/12b3fd62cc48a0bd7b15b3ef06fe85e637505645))

## [3.71.3](https://github.com/tolgee/tolgee-platform/compare/v3.71.2...v3.71.3) (2024-09-02)


### Bug Fixes

* Auto translation triggering on Single Step Import ([#2447](https://github.com/tolgee/tolgee-platform/issues/2447)) ([032007b](https://github.com/tolgee/tolgee-platform/commit/032007b407bb64ecfda16b69ea939ee1a49ab7af))

## [3.71.2](https://github.com/tolgee/tolgee-platform/compare/v3.71.1...v3.71.2) (2024-08-22)


### Bug Fixes

* Import > Constraint violation when empty code reference ([#2440](https://github.com/tolgee/tolgee-platform/issues/2440)) ([f949d73](https://github.com/tolgee/tolgee-platform/commit/f949d7336aaa80e5276ef6a0e10b4979dde60092))

## [3.71.1](https://github.com/tolgee/tolgee-platform/compare/v3.71.0...v3.71.1) (2024-08-12)


### Bug Fixes

* slack > auto translate event ([#2431](https://github.com/tolgee/tolgee-platform/issues/2431)) ([d6f8b30](https://github.com/tolgee/tolgee-platform/commit/d6f8b307b6c92bcdcc27df17a142e604962ac3bb))

# [3.71.0](https://github.com/tolgee/tolgee-platform/compare/v3.70.8...v3.71.0) (2024-08-06)


### Features

* Ability to only update translations and not add new keys in import ([#2413](https://github.com/tolgee/tolgee-platform/issues/2413)) ([1f7ed02](https://github.com/tolgee/tolgee-platform/commit/1f7ed0229a1d922312278555b78e9afc59414f90))

## [3.70.8](https://github.com/tolgee/tolgee-platform/compare/v3.70.7...v3.70.8) (2024-08-03)


### Bug Fixes

* Lazy loading error when loading initial user ([#2429](https://github.com/tolgee/tolgee-platform/issues/2429)) ([b111e5e](https://github.com/tolgee/tolgee-platform/commit/b111e5e4e0ca5268971f576cb2ba3720978b57bb))

## [3.70.7](https://github.com/tolgee/tolgee-platform/compare/v3.70.6...v3.70.7) (2024-08-02)


### Bug Fixes

* email resend sign up view fix ([#2421](https://github.com/tolgee/tolgee-platform/issues/2421)) ([c1d79f8](https://github.com/tolgee/tolgee-platform/commit/c1d79f88796c9de20419d2db4e5419092b97391c))

## [3.70.6](https://github.com/tolgee/tolgee-platform/compare/v3.70.5...v3.70.6) (2024-07-30)


### Bug Fixes

* snake case language template placeholder ([#2423](https://github.com/tolgee/tolgee-platform/issues/2423)) ([98d1904](https://github.com/tolgee/tolgee-platform/commit/98d1904d71bd646edb7af165fe668da833b057c3))

## [3.70.5](https://github.com/tolgee/tolgee-platform/compare/v3.70.4...v3.70.5) (2024-07-30)


### Bug Fixes

* Soft delete language issues ([#2424](https://github.com/tolgee/tolgee-platform/issues/2424)) ([2d55a2a](https://github.com/tolgee/tolgee-platform/commit/2d55a2a7281233f0deec3323d176a94480096c84))

## [3.70.4](https://github.com/tolgee/tolgee-platform/compare/v3.70.3...v3.70.4) (2024-07-24)


### Bug Fixes

* Regenerate never expiring API key / PAT ([#2419](https://github.com/tolgee/tolgee-platform/issues/2419)) ([2e9a3f2](https://github.com/tolgee/tolgee-platform/commit/2e9a3f2307c0ad8e2109cd9b249aeac214606d66))
* Support utf-16 in .strings files ([#2416](https://github.com/tolgee/tolgee-platform/issues/2416)) ([aa55cc0](https://github.com/tolgee/tolgee-platform/commit/aa55cc0fae1cdf6379ae7afc248efc2777c7f5ea))

## [3.70.3](https://github.com/tolgee/tolgee-platform/compare/v3.70.2...v3.70.3) (2024-07-24)


### Performance Improvements

* Make lazy initialization enabled back again ([#2417](https://github.com/tolgee/tolgee-platform/issues/2417)) ([f3c3359](https://github.com/tolgee/tolgee-platform/commit/f3c3359af48b91fdf6ab971fae8608a57d7f4b1c))

## [3.70.2](https://github.com/tolgee/tolgee-platform/compare/v3.70.1...v3.70.2) (2024-07-23)


### Bug Fixes

* Remove EmailVerification entity from UserAccountDto ([#2415](https://github.com/tolgee/tolgee-platform/issues/2415)) ([9755d7c](https://github.com/tolgee/tolgee-platform/commit/9755d7c76680f53d9a667853d396cef535b94fb7))

## [3.70.1](https://github.com/tolgee/tolgee-platform/compare/v3.70.0...v3.70.1) (2024-07-22)


### Bug Fixes

* signup autocomplete fields ([#2414](https://github.com/tolgee/tolgee-platform/issues/2414)) ([2a18592](https://github.com/tolgee/tolgee-platform/commit/2a18592414c381a7864af35902de87695fc7095c))

# [3.70.0](https://github.com/tolgee/tolgee-platform/compare/v3.69.0...v3.70.0) (2024-07-17)


### Features

* demo project for self hosted ([#2410](https://github.com/tolgee/tolgee-platform/issues/2410)) ([43a4c1a](https://github.com/tolgee/tolgee-platform/commit/43a4c1a04d254e0af03d2ae93cdd493306f6ef2d))

# [3.69.0](https://github.com/tolgee/tolgee-platform/compare/v3.68.2...v3.69.0) (2024-07-16)


### Features

* Ability to resend registration email ([#2382](https://github.com/tolgee/tolgee-platform/issues/2382)) ([7017824](https://github.com/tolgee/tolgee-platform/commit/701782435a2d3b6ac6038a7d2e23efd5d095f97a))

## [3.68.2](https://github.com/tolgee/tolgee-platform/compare/v3.68.1...v3.68.2) (2024-07-02)


### Bug Fixes

* enterprise pricing plan ([#2395](https://github.com/tolgee/tolgee-platform/issues/2395)) ([cb1f6ae](https://github.com/tolgee/tolgee-platform/commit/cb1f6ae8c7718dbf3818674210b0fbbe7178870d))
* fix release ([a3ec46f](https://github.com/tolgee/tolgee-platform/commit/a3ec46f174c2477cda68682173d90691a2857e24))

## [3.68.1](https://github.com/tolgee/tolgee-platform/compare/v3.68.0...v3.68.1) (2024-06-28)


### Bug Fixes

* improve release flow ([b101a18](https://github.com/tolgee/tolgee-platform/commit/b101a18fa898e572ea1bbdd86a1a0a3bcc86eda0))

# [3.68.0](https://github.com/tolgee/tolgee-platform/compare/v3.67.0...v3.68.0) (2024-06-28)


### Features

* Add filter for failed keys in batch operation ([#2355](https://github.com/tolgee/tolgee-platform/issues/2355)) ([f7b0e13](https://github.com/tolgee/tolgee-platform/commit/f7b0e134b95fea4301a339d2949ac0c93d16eae5))

# [3.67.0](https://github.com/tolgee/tolgee-platform/compare/v3.66.1...v3.67.0) (2024-06-26)


### Bug Fixes

* possible NPE on language stats when language soft deleted ([#2389](https://github.com/tolgee/tolgee-platform/issues/2389)) ([59bd9a4](https://github.com/tolgee/tolgee-platform/commit/59bd9a43b6030dd19399b5db0adaa658ba9a7b3b))


### Features

* new pricing plans design ([#2374](https://github.com/tolgee/tolgee-platform/issues/2374)) ([6f5762b](https://github.com/tolgee/tolgee-platform/commit/6f5762b6179b702d664d43bf85c45e89c726f131))

## [3.66.1](https://github.com/tolgee/tolgee-platform/compare/v3.66.0...v3.66.1) (2024-06-25)


### Bug Fixes

* .po with ICU should not escape ICU params ([#2387](https://github.com/tolgee/tolgee-platform/issues/2387)) ([d64aa51](https://github.com/tolgee/tolgee-platform/commit/d64aa51023b8687c672ec0571c2ba55f45a6b529))

# [3.66.0](https://github.com/tolgee/tolgee-platform/compare/v3.65.2...v3.66.0) (2024-06-25)


### Features

* export as batch operation ([#2378](https://github.com/tolgee/tolgee-platform/issues/2378)) ([0cf66ad](https://github.com/tolgee/tolgee-platform/commit/0cf66ad0c2758a1a7caec0db8a42d46b3319f3b9))
* unify add buttons labels ([#2380](https://github.com/tolgee/tolgee-platform/issues/2380)) ([10dee8a](https://github.com/tolgee/tolgee-platform/commit/10dee8a8c65403e5fd83149307e9d84e62c82d4b))

## [3.65.2](https://github.com/tolgee/tolgee-platform/compare/v3.65.1...v3.65.2) (2024-06-25)


### Bug Fixes

* .po parser ignores escaped quotes ([#2386](https://github.com/tolgee/tolgee-platform/issues/2386)) ([2bd8e24](https://github.com/tolgee/tolgee-platform/commit/2bd8e24c44102c947a5f5b668932ec71275cd9bd))

## [3.65.1](https://github.com/tolgee/tolgee-platform/compare/v3.65.0...v3.65.1) (2024-06-20)


### Bug Fixes

* add link to docs ([#2376](https://github.com/tolgee/tolgee-platform/issues/2376)) ([db917bd](https://github.com/tolgee/tolgee-platform/commit/db917bdd98dfc414fdae4b48d69ab93465525bad))

# [3.65.0](https://github.com/tolgee/tolgee-platform/compare/v3.64.8...v3.65.0) (2024-06-19)


### Features

* Slack integration ([#2247](https://github.com/tolgee/tolgee-platform/issues/2247)) ([93d56ee](https://github.com/tolgee/tolgee-platform/commit/93d56ee90f981eecbabfe08537fd86da7735b268))

## [3.64.8](https://github.com/tolgee/tolgee-platform/compare/v3.64.7...v3.64.8) (2024-06-13)


### Bug Fixes

* improve tools panels loading and empty states ([#2367](https://github.com/tolgee/tolgee-platform/issues/2367)) ([025b201](https://github.com/tolgee/tolgee-platform/commit/025b201284eebc697e4a1c93a592287926b34ac8))

## [3.64.7](https://github.com/tolgee/tolgee-platform/compare/v3.64.6...v3.64.7) (2024-06-11)


### Bug Fixes

* error handling improvements ([#2361](https://github.com/tolgee/tolgee-platform/issues/2361)) ([e7a269c](https://github.com/tolgee/tolgee-platform/commit/e7a269cc56710da960dca84d7664c1ec8c76c73a))

## [3.64.6](https://github.com/tolgee/tolgee-platform/compare/v3.64.5...v3.64.6) (2024-06-10)


### Bug Fixes

* Soft delete language, machine translation, translation memory UI enhancements ([#2354](https://github.com/tolgee/tolgee-platform/issues/2354)) ([b1450b6](https://github.com/tolgee/tolgee-platform/commit/b1450b66f8840e4c1de6030aa437517f28298602))

## [3.64.5](https://github.com/tolgee/tolgee-platform/compare/v3.64.4...v3.64.5) (2024-06-08)


### Bug Fixes

* Don't move to GIST index ([4f0a79a](https://github.com/tolgee/tolgee-platform/commit/4f0a79a5c2d02c0491def89afe6d7657362c5ff9))

## [3.64.4](https://github.com/tolgee/tolgee-platform/compare/v3.64.3...v3.64.4) (2024-06-08)


### Bug Fixes

* Make Translation Memory faster & enable large project import ([#2352](https://github.com/tolgee/tolgee-platform/issues/2352)) ([467ac9d](https://github.com/tolgee/tolgee-platform/commit/467ac9dd9e3d9f1952f6e56c3fdd2b29dcb041a2))

## [3.64.3](https://github.com/tolgee/tolgee-platform/compare/v3.64.2...v3.64.3) (2024-06-08)


### Bug Fixes

* Make Translation Memory faster & enable large project import ([#2352](https://github.com/tolgee/tolgee-platform/issues/2352)) ([0b9d5c0](https://github.com/tolgee/tolgee-platform/commit/0b9d5c02850204dcf80e1606c61479912f2baa54))


### Performance Improvements

* Add index so it filters by namespace faster ([#2353](https://github.com/tolgee/tolgee-platform/issues/2353)) ([2802c10](https://github.com/tolgee/tolgee-platform/commit/2802c1076781e9374679e750b5dffd118245e80a))

## [3.64.2](https://github.com/tolgee/tolgee-platform/compare/v3.64.1...v3.64.2) (2024-06-08)


### Bug Fixes

* Import timeout issues ([#2350](https://github.com/tolgee/tolgee-platform/issues/2350)) ([8b50781](https://github.com/tolgee/tolgee-platform/commit/8b5078153784097df1cb8d75682afec562a7fb84))

## [3.64.1](https://github.com/tolgee/tolgee-platform/compare/v3.64.0...v3.64.1) (2024-06-07)


### Bug Fixes

* Make batch MT translation less concurrent ([#2351](https://github.com/tolgee/tolgee-platform/issues/2351)) ([094bf6c](https://github.com/tolgee/tolgee-platform/commit/094bf6c5e479d48aff83e0bea5a91ca15c8543f4))

# [3.64.0](https://github.com/tolgee/tolgee-platform/compare/v3.63.4...v3.64.0) (2024-06-07)


### Bug Fixes

* billing indicator more red and working in safari ([#2349](https://github.com/tolgee/tolgee-platform/issues/2349)) ([2628cdd](https://github.com/tolgee/tolgee-platform/commit/2628cdd069bae123181292de93a90272bd91bbb5))


### Features

* dashboard project id ([#2347](https://github.com/tolgee/tolgee-platform/issues/2347)) ([8fff975](https://github.com/tolgee/tolgee-platform/commit/8fff975e5c1554214602061e03f9d68126a33881))

## [3.63.4](https://github.com/tolgee/tolgee-platform/compare/v3.63.3...v3.63.4) (2024-06-06)


### Bug Fixes

* improve signup screen to avoid mistakes ([#2344](https://github.com/tolgee/tolgee-platform/issues/2344)) ([7f319a9](https://github.com/tolgee/tolgee-platform/commit/7f319a9fafee6b56e9b8344fef4cbbba37dcc22b))

## [3.63.3](https://github.com/tolgee/tolgee-platform/compare/v3.63.2...v3.63.3) (2024-06-06)


### Bug Fixes

* history items selectable ([#2327](https://github.com/tolgee/tolgee-platform/issues/2327)) ([43ed652](https://github.com/tolgee/tolgee-platform/commit/43ed6526b2692e3dce101679c682c70aeeb066f6))

## [3.63.2](https://github.com/tolgee/tolgee-platform/compare/v3.63.1...v3.63.2) (2024-06-06)


### Bug Fixes

* add translation for tagging operation ([#2343](https://github.com/tolgee/tolgee-platform/issues/2343)) ([2b23e53](https://github.com/tolgee/tolgee-platform/commit/2b23e535a38803b61b5f9dfb782afc53251f1ce7))

## [3.63.1](https://github.com/tolgee/tolgee-platform/compare/v3.63.0...v3.63.1) (2024-06-05)


### Bug Fixes

* Wrong batch job status and error message ([#2342](https://github.com/tolgee/tolgee-platform/issues/2342)) ([26ee281](https://github.com/tolgee/tolgee-platform/commit/26ee281498091477b965870966f77dcca633c1fe))

# [3.63.0](https://github.com/tolgee/tolgee-platform/compare/v3.62.2...v3.63.0) (2024-06-04)


### Bug Fixes

* tagging CI ([a3aeefb](https://github.com/tolgee/tolgee-platform/commit/a3aeefb2d4e23626699fe35f3b2c7c1944bfae8b))


### Features

* tolgee cli 2 announcement ([#2340](https://github.com/tolgee/tolgee-platform/issues/2340)) ([fed1f92](https://github.com/tolgee/tolgee-platform/commit/fed1f92ad47837a6674754886ea6057897271ff7))

# [3.63.0](https://github.com/tolgee/tolgee-platform/compare/v3.62.2...v3.63.0) (2024-06-04)


### Features

* tolgee cli 2 announcement ([#2340](https://github.com/tolgee/tolgee-platform/issues/2340)) ([fed1f92](https://github.com/tolgee/tolgee-platform/commit/fed1f92ad47837a6674754886ea6057897271ff7))

## [3.62.2](https://github.com/tolgee/tolgee-platform/compare/v3.62.1...v3.62.2) (2024-06-03)


### Bug Fixes

* ICU detection with plural & number support ([#2335](https://github.com/tolgee/tolgee-platform/issues/2335)) ([1d57c22](https://github.com/tolgee/tolgee-platform/commit/1d57c2239d17361827d60e28e5f30b540b19b052))
* keys delete permission on import ([#2339](https://github.com/tolgee/tolgee-platform/issues/2339)) ([86c4015](https://github.com/tolgee/tolgee-platform/commit/86c4015a1f65598a4439bc771aaaced0802885db))

## [3.62.1](https://github.com/tolgee/tolgee-platform/compare/v3.62.0...v3.62.1) (2024-05-31)


### Bug Fixes

* .properties file import broken -> force commons-lang3 version ([#2333](https://github.com/tolgee/tolgee-platform/issues/2333)) ([303ede0](https://github.com/tolgee/tolgee-platform/commit/303ede0983f7a0689e94c090a4fdc30ccc6267ec))

# [3.62.0](https://github.com/tolgee/tolgee-platform/compare/v3.61.3...v3.62.0) (2024-05-31)


### Features

* Single step import & export enhancements for CLI ([#2142](https://github.com/tolgee/tolgee-platform/issues/2142)) ([ecdf37a](https://github.com/tolgee/tolgee-platform/commit/ecdf37a17fd3c5fc1a7ad4e3d5ea7fd41d7f5638))

## [3.61.3](https://github.com/tolgee/tolgee-platform/compare/v3.61.2...v3.61.3) (2024-05-31)


### Bug Fixes

* Select right job status on cancellation ([#2329](https://github.com/tolgee/tolgee-platform/issues/2329)) ([506c603](https://github.com/tolgee/tolgee-platform/commit/506c60397088b0979137cd9d1844e05ce73ab4b8))

## [3.61.2](https://github.com/tolgee/tolgee-platform/compare/v3.61.1...v3.61.2) (2024-05-27)


### Bug Fixes

* error when user subscribes to new plan and is redirecting ([#2323](https://github.com/tolgee/tolgee-platform/issues/2323)) ([779cf3d](https://github.com/tolgee/tolgee-platform/commit/779cf3d0945b7868a51a557a93ae674cae7d3983))

## [3.61.1](https://github.com/tolgee/tolgee-platform/compare/v3.61.0...v3.61.1) (2024-05-24)


### Bug Fixes

* Remove false positives of format detection ([#2310](https://github.com/tolgee/tolgee-platform/issues/2310)) ([289772f](https://github.com/tolgee/tolgee-platform/commit/289772f59ff9a34af13d4be65b2cd76dab0afd05))

# [3.61.0](https://github.com/tolgee/tolgee-platform/compare/v3.60.0...v3.61.0) (2024-05-17)


### Features

* new login page ([#2309](https://github.com/tolgee/tolgee-platform/issues/2309)) ([b91b371](https://github.com/tolgee/tolgee-platform/commit/b91b3714c4f2f4a0d4789b7a01d7f0cb2e6f9005))

# [3.60.0](https://github.com/tolgee/tolgee-platform/compare/v3.59.7...v3.60.0) (2024-05-16)


### Features

* Demo project enhancements ([#2305](https://github.com/tolgee/tolgee-platform/issues/2305)) ([b652195](https://github.com/tolgee/tolgee-platform/commit/b6521952639b0cc9962c1ba3d79d819264b27bfc))

## [3.59.7](https://github.com/tolgee/tolgee-platform/compare/v3.59.6...v3.59.7) (2024-04-30)


### Bug Fixes

* XLIFF files > unescape the XML entities ([#2294](https://github.com/tolgee/tolgee-platform/issues/2294)) ([5d0e1ee](https://github.com/tolgee/tolgee-platform/commit/5d0e1ee648981797115a25428313cd67e5450eb7))

## [3.59.6](https://github.com/tolgee/tolgee-platform/compare/v3.59.5...v3.59.6) (2024-04-30)


### Bug Fixes

* respect namespace in url in single key view ([#2291](https://github.com/tolgee/tolgee-platform/issues/2291)) ([f5c95ab](https://github.com/tolgee/tolgee-platform/commit/f5c95ab8c900b8b1705124b61c7808d1f8190951))

## [3.59.5](https://github.com/tolgee/tolgee-platform/compare/v3.59.4...v3.59.5) (2024-04-29)


### Bug Fixes

* Prevent slug regenerating for server content storage ([#2288](https://github.com/tolgee/tolgee-platform/issues/2288)) ([0a8372f](https://github.com/tolgee/tolgee-platform/commit/0a8372f91acb7c7446254d814148e9ebd40b8d0f))
* Stuck job handling and cancellation ([#2286](https://github.com/tolgee/tolgee-platform/issues/2286)) ([b157214](https://github.com/tolgee/tolgee-platform/commit/b15721417363279da06bf7a0b4f5894f2c11ddbc))

## [3.59.4](https://github.com/tolgee/tolgee-platform/compare/v3.59.3...v3.59.4) (2024-04-27)


### Bug Fixes

* Activity relation storing ([#2285](https://github.com/tolgee/tolgee-platform/issues/2285)) ([d503bde](https://github.com/tolgee/tolgee-platform/commit/d503bdeaffa8d46cd731d1722a15a4ac3d52a8e9))

## [3.59.3](https://github.com/tolgee/tolgee-platform/compare/v3.59.2...v3.59.3) (2024-04-24)


### Bug Fixes

* mt credits rename button ([#2279](https://github.com/tolgee/tolgee-platform/issues/2279)) ([03f0fd3](https://github.com/tolgee/tolgee-platform/commit/03f0fd3b9a7f51ba751e2d8225369f004060c594))

## [3.59.2](https://github.com/tolgee/tolgee-platform/compare/v3.59.1...v3.59.2) (2024-04-24)


### Bug Fixes

* portuguese flag ([#2277](https://github.com/tolgee/tolgee-platform/issues/2277)) ([2d2ca96](https://github.com/tolgee/tolgee-platform/commit/2d2ca96695d4074019cacfb18ded51d6bbc9bd41))

## [3.59.1](https://github.com/tolgee/tolgee-platform/compare/v3.59.0...v3.59.1) (2024-04-23)


### Bug Fixes

* API docs -> set translations operation ([#2276](https://github.com/tolgee/tolgee-platform/issues/2276)) ([2ed11b5](https://github.com/tolgee/tolgee-platform/commit/2ed11b5f567abc42543c2ad051706aaea656a364)), closes [#2275](https://github.com/tolgee/tolgee-platform/issues/2275)

# [3.59.0](https://github.com/tolgee/tolgee-platform/compare/v3.58.0...v3.59.0) (2024-04-22)


### Bug Fixes

* Delete/disable user when over free plan seat limit ([#2267](https://github.com/tolgee/tolgee-platform/issues/2267)) ([4bd59bd](https://github.com/tolgee/tolgee-platform/commit/4bd59bd94e8958c495d60d980dd3849aedf6b756)), closes [#2219](https://github.com/tolgee/tolgee-platform/issues/2219)
* improve translation filters API docs ([#2268](https://github.com/tolgee/tolgee-platform/issues/2268)) ([77fe20a](https://github.com/tolgee/tolgee-platform/commit/77fe20ad20067b161e1168261eb170f1074b6dfa)), closes [#2229](https://github.com/tolgee/tolgee-platform/issues/2229)


### Features

* Expose supported machine translation providers info ([#2269](https://github.com/tolgee/tolgee-platform/issues/2269)) ([ccdbcbe](https://github.com/tolgee/tolgee-platform/commit/ccdbcbe8cef888b9477fbc6baddab1161450b092))
* Pruning Content Delivery & custom slug for Content Storages ([#2256](https://github.com/tolgee/tolgee-platform/issues/2256)) ([f6e6d90](https://github.com/tolgee/tolgee-platform/commit/f6e6d9091c31c636667b7ce9459cf0abb755fc0b))

# [3.58.0](https://github.com/tolgee/tolgee-platform/compare/v3.57.5...v3.58.0) (2024-04-20)


### Bug Fixes

* Update supported languages of MT providers ([#2266](https://github.com/tolgee/tolgee-platform/issues/2266)) ([e66b180](https://github.com/tolgee/tolgee-platform/commit/e66b1808b2770c99011fc1f84c802a71d2eac739))


### Features

* Allow multiple Google Workspace domains for user authentication ([#2139](https://github.com/tolgee/tolgee-platform/issues/2139)) ([a01a970](https://github.com/tolgee/tolgee-platform/commit/a01a9703b0ab3652ecdafbee2cf6c0c5a58ebb3d))

## [3.57.5](https://github.com/tolgee/tolgee-platform/compare/v3.57.4...v3.57.5) (2024-04-19)


### Bug Fixes

* OpenApi spec to pass openapi-generator validation ([#2263](https://github.com/tolgee/tolgee-platform/issues/2263)) ([71fca25](https://github.com/tolgee/tolgee-platform/commit/71fca25009ac46e4f4bc89f61c16179cee2bf922))

## [3.57.4](https://github.com/tolgee/tolgee-platform/compare/v3.57.3...v3.57.4) (2024-04-17)


### Bug Fixes

* Admin should not bypass auth when using API key ([#2257](https://github.com/tolgee/tolgee-platform/issues/2257)) ([a0d8610](https://github.com/tolgee/tolgee-platform/commit/a0d861028d931f8a54387770eaf3a75031b81234))

## [3.57.3](https://github.com/tolgee/tolgee-platform/compare/v3.57.2...v3.57.3) (2024-04-17)


### Bug Fixes

* preselect only necessary scopes when creating project api key ([#2255](https://github.com/tolgee/tolgee-platform/issues/2255)) ([66c2c52](https://github.com/tolgee/tolgee-platform/commit/66c2c52abd9f1c6f7678742543ff45efbd0dc1d7))
* unify integrations ([#2252](https://github.com/tolgee/tolgee-platform/issues/2252)) ([c922036](https://github.com/tolgee/tolgee-platform/commit/c9220363799015be66778c8de29d9b78f803e52b))

## [3.57.2](https://github.com/tolgee/tolgee-platform/compare/v3.57.1...v3.57.2) (2024-04-17)


### Bug Fixes

* add enterprise plan to platform billing ([#2251](https://github.com/tolgee/tolgee-platform/issues/2251)) ([3ea21b8](https://github.com/tolgee/tolgee-platform/commit/3ea21b83d5b537b3f661fe59ba252d8f1e7a7996))
* Translation endpoints permission check ([#2254](https://github.com/tolgee/tolgee-platform/issues/2254)) ([f712139](https://github.com/tolgee/tolgee-platform/commit/f71213925d6f80019f841db0ead9baa7488c1821))

## [3.57.1](https://github.com/tolgee/tolgee-platform/compare/v3.57.0...v3.57.1) (2024-04-17)


### Bug Fixes

* chinese flag ([#2250](https://github.com/tolgee/tolgee-platform/issues/2250)) ([71af7c8](https://github.com/tolgee/tolgee-platform/commit/71af7c8b4d400aa2f6f908010e69cb2ad6380454))

# [3.57.0](https://github.com/tolgee/tolgee-platform/compare/v3.56.1...v3.57.0) (2024-04-15)


### Features

* add search field to the flag selector ([#2242](https://github.com/tolgee/tolgee-platform/issues/2242)) ([fd5e70f](https://github.com/tolgee/tolgee-platform/commit/fd5e70f206b034593e259081fcbef4c1f6713f33))

## [3.56.1](https://github.com/tolgee/tolgee-platform/compare/v3.56.0...v3.56.1) (2024-04-11)


### Bug Fixes

* Update vulnerable dependencies ([#2238](https://github.com/tolgee/tolgee-platform/issues/2238)) ([cebc8e2](https://github.com/tolgee/tolgee-platform/commit/cebc8e2cc79a155d61249d891d22c1bc870f570c))

# [3.56.0](https://github.com/tolgee/tolgee-platform/compare/v3.55.1...v3.56.0) (2024-04-10)


### Features

* project default namespace ([#2233](https://github.com/tolgee/tolgee-platform/issues/2233)) ([f124efa](https://github.com/tolgee/tolgee-platform/commit/f124efab16102df5a654b3eff29c334ce03fa864))

## [3.55.1](https://github.com/tolgee/tolgee-platform/compare/v3.55.0...v3.55.1) (2024-04-10)


### Bug Fixes

* Update Tolgee logo in e-mails ([#2237](https://github.com/tolgee/tolgee-platform/issues/2237)) ([ba1e106](https://github.com/tolgee/tolgee-platform/commit/ba1e10659708f58e275ac4c6c8f662c3bf75c126))

# [3.55.0](https://github.com/tolgee/tolgee-platform/compare/v3.54.7...v3.55.0) (2024-04-05)


### Features

* Improve generated API docs ([#2217](https://github.com/tolgee/tolgee-platform/issues/2217)) ([5765572](https://github.com/tolgee/tolgee-platform/commit/576557205d5f18ed477b1db30d191893a3233ee2))

## [3.54.7](https://github.com/tolgee/tolgee-platform/compare/v3.54.6...v3.54.7) (2024-04-03)


### Bug Fixes

* show chat with premium support ([#2215](https://github.com/tolgee/tolgee-platform/issues/2215)) ([5960423](https://github.com/tolgee/tolgee-platform/commit/5960423292036cb467b894bcc04db8a0c888fe8f))

## [3.54.6](https://github.com/tolgee/tolgee-platform/compare/v3.54.5...v3.54.6) (2024-03-28)


### Bug Fixes

* Android iOS escaping ([#2228](https://github.com/tolgee/tolgee-platform/issues/2228)) ([dea6a16](https://github.com/tolgee/tolgee-platform/commit/dea6a16d6715ada22078a5b937fb6aeb835dd0c7))

## [3.54.5](https://github.com/tolgee/tolgee-platform/compare/v3.54.4...v3.54.5) (2024-03-28)


### Bug Fixes

* Sprintf format detection ([#2227](https://github.com/tolgee/tolgee-platform/issues/2227)) ([5e81397](https://github.com/tolgee/tolgee-platform/commit/5e81397973f9631fb405d1b09dc7ea957ae9c28c))

## [3.54.4](https://github.com/tolgee/tolgee-platform/compare/v3.54.3...v3.54.4) (2024-03-28)


### Bug Fixes

* autoredirect when token expired + signup error ([#2223](https://github.com/tolgee/tolgee-platform/issues/2223)) ([b18956e](https://github.com/tolgee/tolgee-platform/commit/b18956eb03cdabfa41d64bb0ccb6ce9ee3e9ca9b))

## [3.54.3](https://github.com/tolgee/tolgee-platform/compare/v3.54.2...v3.54.3) (2024-03-28)


### Bug Fixes

* Redis Caches not evicted properly ([#2224](https://github.com/tolgee/tolgee-platform/issues/2224)) ([98003be](https://github.com/tolgee/tolgee-platform/commit/98003be00752ef6ca0cbbc583c4cf74c70512b63))

## [3.54.2](https://github.com/tolgee/tolgee-platform/compare/v3.54.1...v3.54.2) (2024-03-27)


### Bug Fixes

* Android unescaping & ampersand handling ([#2218](https://github.com/tolgee/tolgee-platform/issues/2218)) ([18c8c49](https://github.com/tolgee/tolgee-platform/commit/18c8c491ed4fea433bea07a1b167b88123c9b36b))

## [3.54.1](https://github.com/tolgee/tolgee-platform/compare/v3.54.0...v3.54.1) (2024-03-27)


### Bug Fixes

* quick start not opening when floating ([#2220](https://github.com/tolgee/tolgee-platform/issues/2220)) ([e4412d0](https://github.com/tolgee/tolgee-platform/commit/e4412d02f6991f9119353d10cfa3964070b9d162))

# [3.54.0](https://github.com/tolgee/tolgee-platform/compare/v3.53.1...v3.54.0) (2024-03-26)


### Features

* Add Ruby YAML support ([#2183](https://github.com/tolgee/tolgee-platform/issues/2183)) ([118ecf7](https://github.com/tolgee/tolgee-platform/commit/118ecf76710683a5ff889b38866be7e1abf7b693))
* improve routing and redirects ([#2210](https://github.com/tolgee/tolgee-platform/issues/2210)) ([74aa4aa](https://github.com/tolgee/tolgee-platform/commit/74aa4aa443ee238779534556daffb74db6c50234))

## [3.53.1](https://github.com/tolgee/tolgee-platform/compare/v3.53.0...v3.53.1) (2024-03-26)


### Bug Fixes

* Android Import/Export fixes ([#2213](https://github.com/tolgee/tolgee-platform/issues/2213)) ([7b3caf7](https://github.com/tolgee/tolgee-platform/commit/7b3caf781e72d9a68fb8bd5d6ec13657c67ac57b))

# [3.53.0](https://github.com/tolgee/tolgee-platform/compare/v3.52.0...v3.53.0) (2024-03-21)


### Features

* add select all checkbox to top ([#2204](https://github.com/tolgee/tolgee-platform/issues/2204)) ([d277693](https://github.com/tolgee/tolgee-platform/commit/d277693f4fe7a32dd18d6ec34ae3cd8f363eb91b))

# [3.52.0](https://github.com/tolgee/tolgee-platform/compare/v3.51.1...v3.52.0) (2024-03-21)


### Features

* new language adding ([#2200](https://github.com/tolgee/tolgee-platform/issues/2200)) ([989eb67](https://github.com/tolgee/tolgee-platform/commit/989eb6737c3e62680977cf956f6631594826653d))

## [3.51.1](https://github.com/tolgee/tolgee-platform/compare/v3.51.0...v3.51.1) (2024-03-19)


### Bug Fixes

* Android Import/Export escaping ([#2192](https://github.com/tolgee/tolgee-platform/issues/2192)) ([9e54529](https://github.com/tolgee/tolgee-platform/commit/9e5452988964d51301a1de9873115c902f7106db))

# [3.51.0](https://github.com/tolgee/tolgee-platform/compare/v3.50.2...v3.51.0) (2024-03-19)


### Features

* support for tags with attributes & tooltips in editor ([#2194](https://github.com/tolgee/tolgee-platform/issues/2194)) ([ba82cf6](https://github.com/tolgee/tolgee-platform/commit/ba82cf648b16ce4f8918e3294d17f104ba57228d))

## [3.50.2](https://github.com/tolgee/tolgee-platform/compare/v3.50.1...v3.50.2) (2024-03-19)


### Bug Fixes

* Error on project description longer than 255 chars ([#2195](https://github.com/tolgee/tolgee-platform/issues/2195)) ([f06ba24](https://github.com/tolgee/tolgee-platform/commit/f06ba24e679a95e5c0f46fa00cee184ab20fb231))

## [3.50.1](https://github.com/tolgee/tolgee-platform/compare/v3.50.0...v3.50.1) (2024-03-15)


### Bug Fixes

* Apple export to stringsdict and export UI fixes ([#2191](https://github.com/tolgee/tolgee-platform/issues/2191)) ([1741dea](https://github.com/tolgee/tolgee-platform/commit/1741deab1ef652e09d9fd28a321715faf06b2947))

# [3.50.0](https://github.com/tolgee/tolgee-platform/compare/v3.49.12...v3.50.0) (2024-03-15)


### Features

* add help menu ([#2190](https://github.com/tolgee/tolgee-platform/issues/2190)) ([34daec1](https://github.com/tolgee/tolgee-platform/commit/34daec16910e488bd24ddce55a4411960325772f))

## [3.49.12](https://github.com/tolgee/tolgee-platform/compare/v3.49.11...v3.49.12) (2024-03-13)


### Bug Fixes

* show warning when plural change leads to data loss ([#2179](https://github.com/tolgee/tolgee-platform/issues/2179)) ([1e17fb4](https://github.com/tolgee/tolgee-platform/commit/1e17fb403e904470ffe1bcde616aa05c93e1da62))

## [3.49.11](https://github.com/tolgee/tolgee-platform/compare/v3.49.10...v3.49.11) (2024-03-12)


### Bug Fixes

* Wrong JSONArray class ([#2182](https://github.com/tolgee/tolgee-platform/issues/2182)) ([682e31f](https://github.com/tolgee/tolgee-platform/commit/682e31f0a19a593a7d06cb9ef2c9ca6c2f438fbf))

## [3.49.10](https://github.com/tolgee/tolgee-platform/compare/v3.49.9...v3.49.10) (2024-03-12)


### Bug Fixes

* Keep namespaces in Content Delivery edit dialog & empty state ([#2181](https://github.com/tolgee/tolgee-platform/issues/2181)) ([5cf1099](https://github.com/tolgee/tolgee-platform/commit/5cf10999b69751c0f7eca6576d33a920b1c8cd1c))

## [3.49.9](https://github.com/tolgee/tolgee-platform/compare/v3.49.8...v3.49.9) (2024-03-12)


### Bug Fixes

* s3 bucket delete ([#2180](https://github.com/tolgee/tolgee-platform/issues/2180)) ([0121dbe](https://github.com/tolgee/tolgee-platform/commit/0121dbe3e9c34e7160e79cd7ff935448ddf87368))

## [3.49.8](https://github.com/tolgee/tolgee-platform/compare/v3.49.7...v3.49.8) (2024-03-12)


### Bug Fixes

* Fixed activity, more Business events logged ([#2173](https://github.com/tolgee/tolgee-platform/issues/2173)) ([749c420](https://github.com/tolgee/tolgee-platform/commit/749c42025bf82c9e54915578d3f1764918051a70))

## [3.49.7](https://github.com/tolgee/tolgee-platform/compare/v3.49.6...v3.49.7) (2024-03-12)


### Bug Fixes

* Don't remove plural forms when string changed to no plural ([#2169](https://github.com/tolgee/tolgee-platform/issues/2169)) ([2a32b29](https://github.com/tolgee/tolgee-platform/commit/2a32b29aee7ba271a3dd9a05e3d593ce91ac2adb))

## [3.49.6](https://github.com/tolgee/tolgee-platform/compare/v3.49.5...v3.49.6) (2024-03-12)


### Bug Fixes

* Usage and Invoicing UI fixes ([#2174](https://github.com/tolgee/tolgee-platform/issues/2174)) ([3a68137](https://github.com/tolgee/tolgee-platform/commit/3a68137c81323a312bf8934b9027e46f09978ed2))

## [3.49.5](https://github.com/tolgee/tolgee-platform/compare/v3.49.4...v3.49.5) (2024-03-09)


### Bug Fixes

* New lines in Apple .strings import ([#2167](https://github.com/tolgee/tolgee-platform/issues/2167)) ([8ddb1cd](https://github.com/tolgee/tolgee-platform/commit/8ddb1cdbb0a9b2e0c11547748c4622d4805f169c))
* plural variable auto naming when there is a valid ICU ([#2164](https://github.com/tolgee/tolgee-platform/issues/2164)) ([fc19366](https://github.com/tolgee/tolgee-platform/commit/fc19366bdb7e30750a596e3b6eacf58dadbf78ca))
* Wait for postgres startup ([#2168](https://github.com/tolgee/tolgee-platform/issues/2168)) ([f841ac3](https://github.com/tolgee/tolgee-platform/commit/f841ac38fb8679d3df67c1a4cea992e08f05ae2a))
* Wait for postgres using separate datasource ([#2170](https://github.com/tolgee/tolgee-platform/issues/2170)) ([0110ec8](https://github.com/tolgee/tolgee-platform/commit/0110ec890323c58e150fedb458be89b129c0ef20))

## [3.49.4](https://github.com/tolgee/tolgee-platform/compare/v3.49.3...v3.49.4) (2024-03-08)


### Bug Fixes

* Wait for postgres startup ([#2163](https://github.com/tolgee/tolgee-platform/issues/2163)) ([c808589](https://github.com/tolgee/tolgee-platform/commit/c808589d4b6c08b5f078a2398a1afedb0ac29695))

## [3.49.3](https://github.com/tolgee/tolgee-platform/compare/v3.49.2...v3.49.3) (2024-03-06)


### Bug Fixes

* Scale of MT Credits price ([#2158](https://github.com/tolgee/tolgee-platform/issues/2158)) ([27c0dfd](https://github.com/tolgee/tolgee-platform/commit/27c0dfd0bbabb5b8b6079a0e12b336d48d5178b7))

## [3.49.2](https://github.com/tolgee/tolgee-platform/compare/v3.49.1...v3.49.2) (2024-03-06)


### Bug Fixes

* update tolgee SDK ([#2156](https://github.com/tolgee/tolgee-platform/issues/2156)) ([79c0022](https://github.com/tolgee/tolgee-platform/commit/79c0022f870a2f7fe41d46d8225f546ad78eabf1))

## [3.49.1](https://github.com/tolgee/tolgee-platform/compare/v3.49.0...v3.49.1) (2024-03-06)


### Bug Fixes

* post release fixes - MT/TM + invalid language tags ([#2155](https://github.com/tolgee/tolgee-platform/issues/2155)) ([7f96f8a](https://github.com/tolgee/tolgee-platform/commit/7f96f8aa474476c2627d892948444eb35cc812d5))

# [3.49.0](https://github.com/tolgee/tolgee-platform/compare/v3.48.4...v3.49.0) (2024-03-05)


### Features

* Visual editor & Formats support ([#2145](https://github.com/tolgee/tolgee-platform/issues/2145)) ([7fef4e3](https://github.com/tolgee/tolgee-platform/commit/7fef4e3fe5f8c2c3fcd893359df92fde26c73921))

## [3.48.4](https://github.com/tolgee/tolgee-platform/compare/v3.48.3...v3.48.4) (2024-02-23)


### Bug Fixes

* Automations stop to work due to wrong caching ([#2141](https://github.com/tolgee/tolgee-platform/issues/2141)) ([766b5f7](https://github.com/tolgee/tolgee-platform/commit/766b5f77b548fbf9da747dc178ccf5f4f61f65e8))

## [3.48.3](https://github.com/tolgee/tolgee-platform/compare/v3.48.2...v3.48.3) (2024-02-20)


### Bug Fixes

* switch to brasil flag for portuguese (translator is Brasilian) ([#2137](https://github.com/tolgee/tolgee-platform/issues/2137)) ([77628a8](https://github.com/tolgee/tolgee-platform/commit/77628a82a11d6bc01165ae47183572886c23eb37))

## [3.48.2](https://github.com/tolgee/tolgee-platform/compare/v3.48.1...v3.48.2) (2024-02-15)


### Bug Fixes

* Custom Content Storage secret updating ([#2135](https://github.com/tolgee/tolgee-platform/issues/2135)) ([8a5421c](https://github.com/tolgee/tolgee-platform/commit/8a5421c4d4a25ff0e41a25cfdfd2e8c9e679c5a0))

## [3.48.1](https://github.com/tolgee/tolgee-platform/compare/v3.48.0...v3.48.1) (2024-02-09)


### Bug Fixes

* Upgrade redisson (fixes writing to read-only replicas) ([#2121](https://github.com/tolgee/tolgee-platform/issues/2121)) ([bfafd7e](https://github.com/tolgee/tolgee-platform/commit/bfafd7ea5413df97b5bf17ff419d197496c3a50b))

# [3.48.0](https://github.com/tolgee/tolgee-platform/compare/v3.47.1...v3.48.0) (2024-02-02)


### Bug Fixes

* Fix wrong pricing plan description ([#2119](https://github.com/tolgee/tolgee-platform/issues/2119)) ([69e4043](https://github.com/tolgee/tolgee-platform/commit/69e40437b1a1044c9f349374dad1bf50841525ca))


### Features

* Enable free self-hosted licenses for open-source and schools ([#2117](https://github.com/tolgee/tolgee-platform/issues/2117)) ([8bff206](https://github.com/tolgee/tolgee-platform/commit/8bff2062d1285ee4c58649af8db71342947b1398))

## [3.47.1](https://github.com/tolgee/tolgee-platform/compare/v3.47.0...v3.47.1) (2024-01-29)


### Bug Fixes

* Current permissions -> PAK with no-auth mode  ([#2113](https://github.com/tolgee/tolgee-platform/issues/2113)) ([51e2251](https://github.com/tolgee/tolgee-platform/commit/51e2251a3e624c6a7fcb9f2a057c374874c86591))

# [3.47.0](https://github.com/tolgee/tolgee-platform/compare/v3.46.4...v3.47.0) (2024-01-26)


### Features

* Limit number of seats on free self-hosted instances ([#2103](https://github.com/tolgee/tolgee-platform/issues/2103)) ([732a033](https://github.com/tolgee/tolgee-platform/commit/732a033b1ad298b56b3ec0aeb3730ce28b789292))

## [3.46.4](https://github.com/tolgee/tolgee-platform/compare/v3.46.3...v3.46.4) (2024-01-25)


### Bug Fixes

* Create automation on webhook creation ([#2106](https://github.com/tolgee/tolgee-platform/issues/2106)) ([2b130e6](https://github.com/tolgee/tolgee-platform/commit/2b130e6a425d8b008dc2288108bb517056c1ae97))

## [3.46.3](https://github.com/tolgee/tolgee-platform/compare/v3.46.2...v3.46.3) (2024-01-25)


### Bug Fixes

* Debouncing job can fail on multiple results returned by key ([#2104](https://github.com/tolgee/tolgee-platform/issues/2104)) ([5fedace](https://github.com/tolgee/tolgee-platform/commit/5fedace428952a716153b84d086f1e430581b004))

## [3.46.2](https://github.com/tolgee/tolgee-platform/compare/v3.46.1...v3.46.2) (2024-01-24)


### Bug Fixes

* Minor fixes & better sentry logging ([#2098](https://github.com/tolgee/tolgee-platform/issues/2098)) ([9ee52ca](https://github.com/tolgee/tolgee-platform/commit/9ee52caf26958335fcaef1fdd66df0e9e8a7d3eb))

## [3.46.1](https://github.com/tolgee/tolgee-platform/compare/v3.46.0...v3.46.1) (2024-01-22)


### Bug Fixes

* Cannot convert Namespace to String ([#2101](https://github.com/tolgee/tolgee-platform/issues/2101)) ([f130bfd](https://github.com/tolgee/tolgee-platform/commit/f130bfd004d1eb82cf2a3fc20b78484ce08da2e4))

# [3.46.0](https://github.com/tolgee/tolgee-platform/compare/v3.45.9...v3.46.0) (2024-01-22)


### Features

* Key Description, Tolgee AI Translator on self-hosted, AI prompt customizations ([#2092](https://github.com/tolgee/tolgee-platform/issues/2092)) ([ed58f62](https://github.com/tolgee/tolgee-platform/commit/ed58f6254d2dcd98d419123608550f2c9635a34e))

## [3.45.9](https://github.com/tolgee/tolgee-platform/compare/v3.45.8...v3.45.9) (2024-01-18)


### Bug Fixes

* New pricing announcement ([#2091](https://github.com/tolgee/tolgee-platform/issues/2091)) ([d7fe539](https://github.com/tolgee/tolgee-platform/commit/d7fe5398bb181b08da5db895615242543717fd9d))

## [3.45.8](https://github.com/tolgee/tolgee-platform/compare/v3.45.7...v3.45.8) (2024-01-17)


### Bug Fixes

* API Key regeneration ([#2085](https://github.com/tolgee/tolgee-platform/issues/2085)) ([808af0c](https://github.com/tolgee/tolgee-platform/commit/808af0cedcd2e9bca175df9737c24f6e6d1c07d3))

## [3.45.7](https://github.com/tolgee/tolgee-platform/compare/v3.45.6...v3.45.7) (2024-01-17)


### Bug Fixes

* Content delivery -> All namespaces exporting new namespaces ([#2087](https://github.com/tolgee/tolgee-platform/issues/2087)) ([8cb0151](https://github.com/tolgee/tolgee-platform/commit/8cb015106333e67fdd27c7a3a3bd21f223f84bf9))

## [3.45.6](https://github.com/tolgee/tolgee-platform/compare/v3.45.5...v3.45.6) (2024-01-17)


### Bug Fixes

* signup view broken layout ([#2081](https://github.com/tolgee/tolgee-platform/issues/2081)) ([9fb05a6](https://github.com/tolgee/tolgee-platform/commit/9fb05a6b6ebd62f26d3419f261e72478f001a7bb))

## [3.45.5](https://github.com/tolgee/tolgee-platform/compare/v3.45.4...v3.45.5) (2024-01-16)


### Bug Fixes

* Allow API access to more endpoints for project management ([#2080](https://github.com/tolgee/tolgee-platform/issues/2080)) ([8540846](https://github.com/tolgee/tolgee-platform/commit/8540846573608eb6c770d91d3b7ab33c6fd742d6))

## [3.45.4](https://github.com/tolgee/tolgee-platform/compare/v3.45.3...v3.45.4) (2024-01-15)


### Bug Fixes

* Allow API access for MT settings controller ([#2079](https://github.com/tolgee/tolgee-platform/issues/2079)) ([71d8452](https://github.com/tolgee/tolgee-platform/commit/71d84520a1b04f8b72a9aff621d48adf980e1c15))

## [3.45.3](https://github.com/tolgee/tolgee-platform/compare/v3.45.2...v3.45.3) (2024-01-15)


### Bug Fixes

* ReCaptcha availability in China ([#2078](https://github.com/tolgee/tolgee-platform/issues/2078)) ([3307eca](https://github.com/tolgee/tolgee-platform/commit/3307eca9cf0484428db74fb23212a689e9204a03))

## [3.45.2](https://github.com/tolgee/tolgee-platform/compare/v3.45.1...v3.45.2) (2024-01-15)


### Bug Fixes

* Publish to Content Delivery Storage debouncing ([#2077](https://github.com/tolgee/tolgee-platform/issues/2077)) ([ce24018](https://github.com/tolgee/tolgee-platform/commit/ce24018a496946b7e247ac5da4ca707218ccbb23))

## [3.45.1](https://github.com/tolgee/tolgee-platform/compare/v3.45.0...v3.45.1) (2024-01-10)


### Bug Fixes

* make project search field less confusing ([#2069](https://github.com/tolgee/tolgee-platform/issues/2069)) ([73cc4d8](https://github.com/tolgee/tolgee-platform/commit/73cc4d86102da2427d9834d2fa999b6984e97f43))

# [3.45.0](https://github.com/tolgee/tolgee-platform/compare/v3.44.4...v3.45.0) (2024-01-08)


### Bug Fixes

* no auth mode ([#2068](https://github.com/tolgee/tolgee-platform/issues/2068)) ([ea1ff42](https://github.com/tolgee/tolgee-platform/commit/ea1ff423da85baaf3f0e629b1c49e6a3e297be51))


### Features

* move top bar switches to user menu ([#2066](https://github.com/tolgee/tolgee-platform/issues/2066)) ([3926266](https://github.com/tolgee/tolgee-platform/commit/392626609b69ee26ff64dcf14ad9d50446547087))

## [3.44.4](https://github.com/tolgee/tolgee-platform/compare/v3.44.3...v3.44.4) (2024-01-05)


### Bug Fixes

* fixes in labels and hints ([#2064](https://github.com/tolgee/tolgee-platform/issues/2064)) ([76b29c4](https://github.com/tolgee/tolgee-platform/commit/76b29c421066dea991f5219110a3f568d0ae9481))
* Import ConstraintViolationException ([#2065](https://github.com/tolgee/tolgee-platform/issues/2065)) ([1592cc7](https://github.com/tolgee/tolgee-platform/commit/1592cc7499dc8c0b0fe2d0fb58eb309ea2493909))

## [3.44.3](https://github.com/tolgee/tolgee-platform/compare/v3.44.2...v3.44.3) (2024-01-05)


### Bug Fixes

* improve quick start ([#2061](https://github.com/tolgee/tolgee-platform/issues/2061)) ([793a007](https://github.com/tolgee/tolgee-platform/commit/793a007b0b290ec07838e0fd1d641e377a036bb2))

## [3.44.2](https://github.com/tolgee/tolgee-platform/compare/v3.44.1...v3.44.2) (2024-01-05)


### Bug Fixes

* hide languages that are not editable when creating new key ([#2059](https://github.com/tolgee/tolgee-platform/issues/2059)) ([cae1932](https://github.com/tolgee/tolgee-platform/commit/cae1932c7dd353f603ec5f29f102b011ee41b950))

## [3.44.1](https://github.com/tolgee/tolgee-platform/compare/v3.44.0...v3.44.1) (2024-01-04)


### Bug Fixes

* Update PostHog SDKs ([#2058](https://github.com/tolgee/tolgee-platform/issues/2058)) ([9058aff](https://github.com/tolgee/tolgee-platform/commit/9058aff02117446449582be557a3ab77895fbe09))

# [3.44.0](https://github.com/tolgee/tolgee-platform/compare/v3.43.3...v3.44.0) (2024-01-04)


### Features

* migrate FE to VITE & upgrade dependencies ([#2017](https://github.com/tolgee/tolgee-platform/issues/2017)) ([0984e26](https://github.com/tolgee/tolgee-platform/commit/0984e268624756b8063d5a8818c32feaf38077c1))

## [3.43.3](https://github.com/tolgee/tolgee-platform/compare/v3.43.2...v3.43.3) (2024-01-02)


### Bug Fixes

* Remove import unique constraint ([#2056](https://github.com/tolgee/tolgee-platform/issues/2056)) ([01a049a](https://github.com/tolgee/tolgee-platform/commit/01a049a928bdcb36e9da0c84f91a37f135434330))

## [3.43.2](https://github.com/tolgee/tolgee-platform/compare/v3.43.1...v3.43.2) (2023-12-31)


### Bug Fixes

* Import improvements ([#2044](https://github.com/tolgee/tolgee-platform/issues/2044)) ([ce6b70a](https://github.com/tolgee/tolgee-platform/commit/ce6b70ac5c13ceaef4ba3bc96b79c8735ee69b6e))

## [3.43.1](https://github.com/tolgee/tolgee-platform/compare/v3.43.0...v3.43.1) (2023-12-30)


### Bug Fixes

* Snyk security issues (minor), updated ktLint ([#2055](https://github.com/tolgee/tolgee-platform/issues/2055)) ([8e00200](https://github.com/tolgee/tolgee-platform/commit/8e0020012d0b03f47052021101c08e70f43cc48b))

# [3.43.0](https://github.com/tolgee/tolgee-platform/compare/v3.42.7...v3.43.0) (2023-12-28)


### Features

* Add simple properties file importer ([#2050](https://github.com/tolgee/tolgee-platform/issues/2050)) ([11dd90f](https://github.com/tolgee/tolgee-platform/commit/11dd90f2607393094cd48bef7b20e6df37d3f39d)), closes [#2042](https://github.com/tolgee/tolgee-platform/issues/2042)

## [3.42.7](https://github.com/tolgee/tolgee-platform/compare/v3.42.6...v3.42.7) (2023-12-28)


### Bug Fixes

* Automations not exclusive for project ([#2049](https://github.com/tolgee/tolgee-platform/issues/2049)) ([234ad6a](https://github.com/tolgee/tolgee-platform/commit/234ad6adcdc7e96d84678352563df046f9f44f7a))

## [3.42.6](https://github.com/tolgee/tolgee-platform/compare/v3.42.5...v3.42.6) (2023-12-28)


### Bug Fixes

* control buttons not present sometimes ([#2051](https://github.com/tolgee/tolgee-platform/issues/2051)) ([87d6413](https://github.com/tolgee/tolgee-platform/commit/87d641360a0ca2de3546b5b53ac7045aef82142a))

## [3.42.5](https://github.com/tolgee/tolgee-platform/compare/v3.42.4...v3.42.5) (2023-12-27)


### Bug Fixes

* Fix slow cancellation of batch operation ([#2047](https://github.com/tolgee/tolgee-platform/issues/2047)) ([58a43ca](https://github.com/tolgee/tolgee-platform/commit/58a43cadbc9815fc145ce0e74d5bd31a02047495))

## [3.42.4](https://github.com/tolgee/tolgee-platform/compare/v3.42.3...v3.42.4) (2023-12-27)


### Bug Fixes

* Faster context storing ([#2048](https://github.com/tolgee/tolgee-platform/issues/2048)) ([ac8bd00](https://github.com/tolgee/tolgee-platform/commit/ac8bd0057c4d5219b5cf61f4054a017daff6a214))

## [3.42.3](https://github.com/tolgee/tolgee-platform/compare/v3.42.2...v3.42.3) (2023-12-27)


### Bug Fixes

* Fix high memory usages on import ([#2046](https://github.com/tolgee/tolgee-platform/issues/2046)) ([0b3554a](https://github.com/tolgee/tolgee-platform/commit/0b3554a82c473d88f04a09f90f65f11177672f84))

## [3.42.2](https://github.com/tolgee/tolgee-platform/compare/v3.42.1...v3.42.2) (2023-12-26)


### Bug Fixes

* Organization validation constraints too strict ([#2043](https://github.com/tolgee/tolgee-platform/issues/2043)) ([2472861](https://github.com/tolgee/tolgee-platform/commit/2472861c8a0f319312bd1ea1686580c5ca870277))

## [3.42.1](https://github.com/tolgee/tolgee-platform/compare/v3.42.0...v3.42.1) (2023-12-22)


### Bug Fixes

* Onboarding & other UI fixes, security improvements ([#2036](https://github.com/tolgee/tolgee-platform/issues/2036)) ([8cde2c5](https://github.com/tolgee/tolgee-platform/commit/8cde2c55cea0342cc4f5e66aed499ad04f0c1e74))

# [3.42.0](https://github.com/tolgee/tolgee-platform/compare/v3.41.4...v3.42.0) (2023-12-22)


### Features

* Enable big-meta (context storing) in key create / edit endpoints & optimize ([#2005](https://github.com/tolgee/tolgee-platform/issues/2005)) ([166d276](https://github.com/tolgee/tolgee-platform/commit/166d2765b988b6e1d17b47643bcb1e9271c6e731))

## [3.41.4](https://github.com/tolgee/tolgee-platform/compare/v3.41.3...v3.41.4) (2023-12-22)


### Bug Fixes

* Fix auto-translation errors, drop some handled exceptions (sentry) ([#2040](https://github.com/tolgee/tolgee-platform/issues/2040)) ([13e4c7e](https://github.com/tolgee/tolgee-platform/commit/13e4c7ec6caca42587f2ff618958a013ddd945f8))

## [3.41.3](https://github.com/tolgee/tolgee-platform/compare/v3.41.2...v3.41.3) (2023-12-18)


### Bug Fixes

* Import performance ([#2025](https://github.com/tolgee/tolgee-platform/issues/2025)) ([5525cb3](https://github.com/tolgee/tolgee-platform/commit/5525cb32f2dc572af9f48da01e185a94c84e8dd6))

## [3.41.2](https://github.com/tolgee/tolgee-platform/compare/v3.41.1...v3.41.2) (2023-12-18)


### Bug Fixes

* ApiKey Scope NPE and Content Delivery issues ([#2029](https://github.com/tolgee/tolgee-platform/issues/2029)) ([8fc8bc9](https://github.com/tolgee/tolgee-platform/commit/8fc8bc9da9fefaceed38de6b0c2df4318a411fd2))

## [3.41.1](https://github.com/tolgee/tolgee-platform/compare/v3.41.0...v3.41.1) (2023-12-17)


### Bug Fixes

* Fix Sentry logging ([#2026](https://github.com/tolgee/tolgee-platform/issues/2026)) ([761538c](https://github.com/tolgee/tolgee-platform/commit/761538c27e9fc67f6db8a375be1873cae6ed1da1))

# [3.41.0](https://github.com/tolgee/tolgee-platform/compare/v3.40.0...v3.41.0) (2023-12-15)


### Features

* Update to Spring Boot 3, stabilize, project & organization delete performance (soft deleting) ([#1938](https://github.com/tolgee/tolgee-platform/issues/1938)) ([3147302](https://github.com/tolgee/tolgee-platform/commit/3147302b80d9accb5102a676590f5ac558e738b7))

# [3.40.0](https://github.com/tolgee/tolgee-platform/compare/v3.39.0...v3.40.0) (2023-12-13)


### Bug Fixes

* XLIFF export is now compliant with XLIFF1.2 Schema (XSD) ([#2014](https://github.com/tolgee/tolgee-platform/issues/2014)) ([fa9d124](https://github.com/tolgee/tolgee-platform/commit/fa9d12497a0cba57b70cc781ee68cfd6f70cc9f1)), closes [#2015](https://github.com/tolgee/tolgee-platform/issues/2015)


### Features

* quick start guide ([#1917](https://github.com/tolgee/tolgee-platform/issues/1917)) ([f640383](https://github.com/tolgee/tolgee-platform/commit/f64038372ba0fdeb30cb848f8dbea381b0b1fc61))

# [3.39.0](https://github.com/tolgee/tolgee-platform/compare/v3.38.4...v3.39.0) (2023-12-07)


### Features

* Enable state change in complex edit ([#2003](https://github.com/tolgee/tolgee-platform/issues/2003)) ([bf78816](https://github.com/tolgee/tolgee-platform/commit/bf788161cabf9234c8920fe507270f2f302cd539))

## [3.38.4](https://github.com/tolgee/tolgee-platform/compare/v3.38.3...v3.38.4) (2023-12-07)


### Bug Fixes

* handle async dispatch in security interceptors ([#2012](https://github.com/tolgee/tolgee-platform/issues/2012)) ([ba5aa3a](https://github.com/tolgee/tolgee-platform/commit/ba5aa3ac659b549892e3b11a5c89a2f725c3e5b5))

## [3.38.3](https://github.com/tolgee/tolgee-platform/compare/v3.38.2...v3.38.3) (2023-11-28)


### Bug Fixes

* CDN purging ([#2002](https://github.com/tolgee/tolgee-platform/issues/2002)) ([5f04aeb](https://github.com/tolgee/tolgee-platform/commit/5f04aebfbaeb286d3984e37dc71d2c44f102322b))

## [3.38.2](https://github.com/tolgee/tolgee-platform/compare/v3.38.1...v3.38.2) (2023-11-24)


### Bug Fixes

* Licencing test ([2170b1d](https://github.com/tolgee/tolgee-platform/commit/2170b1d54fe5ac9f8b281fda29989ee44448eb44))
* Wrong HTTP client content-type and accept headers ([4d4b51c](https://github.com/tolgee/tolgee-platform/commit/4d4b51cbac7a74efe05eda9dcc838c742ad41148))

## [3.38.1](https://github.com/tolgee/tolgee-platform/compare/v3.38.0...v3.38.1) (2023-11-24)


### Bug Fixes

* Fix wrong content type ([#1998](https://github.com/tolgee/tolgee-platform/issues/1998)) ([24878ee](https://github.com/tolgee/tolgee-platform/commit/24878ee1cace5d891b4c30a507b7c9d1d053b4dc))

# [3.38.0](https://github.com/tolgee/tolgee-platform/compare/v3.37.1...v3.38.0) (2023-11-24)


### Features

* Automations, CDN, Webhooks ([#1905](https://github.com/tolgee/tolgee-platform/issues/1905)) ([a9809ba](https://github.com/tolgee/tolgee-platform/commit/a9809bac89daaaffabfe22be4f984bc11172feb7))

## [3.37.1](https://github.com/tolgee/tolgee-platform/compare/v3.37.0...v3.37.1) (2023-11-12)


### Bug Fixes

* use VITE instead of CRA in integrations ([#1985](https://github.com/tolgee/tolgee-platform/issues/1985)) ([aa7365a](https://github.com/tolgee/tolgee-platform/commit/aa7365a0b0f070a83501c3e69c30f797fcfa178e))

# [3.37.0](https://github.com/tolgee/tolgee-platform/compare/v3.36.2...v3.37.0) (2023-10-31)


### Features

* add tolgee CLI to integration section + fix overflow ([#1981](https://github.com/tolgee/tolgee-platform/issues/1981)) ([0967fb5](https://github.com/tolgee/tolgee-platform/commit/0967fb5460af2730f5e0f6422b0f1d75b29eace5)), closes [#1920](https://github.com/tolgee/tolgee-platform/issues/1920)

## [3.36.2](https://github.com/tolgee/tolgee-platform/compare/v3.36.1...v3.36.2) (2023-10-31)


### Bug Fixes

* improve context overflowing formatting ([#1980](https://github.com/tolgee/tolgee-platform/issues/1980)) ([b00831b](https://github.com/tolgee/tolgee-platform/commit/b00831b2ab9fd2beaa343c001554701264bd0321))

## [3.36.1](https://github.com/tolgee/tolgee-platform/compare/v3.36.0...v3.36.1) (2023-10-27)


### Bug Fixes

* trigger auto-translate from in-context ([#1978](https://github.com/tolgee/tolgee-platform/issues/1978)) ([43b7eb4](https://github.com/tolgee/tolgee-platform/commit/43b7eb44932e8223bf415fcb3188741ec8ac76bb))

# [3.36.0](https://github.com/tolgee/tolgee-platform/compare/v3.35.5...v3.36.0) (2023-10-27)


### Bug Fixes

* tag background lighter ([#1977](https://github.com/tolgee/tolgee-platform/issues/1977)) ([434c0fb](https://github.com/tolgee/tolgee-platform/commit/434c0fb17a8a6531cb748496095e18b0a1ac40b1))


### Features

* disabled translations ([#1976](https://github.com/tolgee/tolgee-platform/issues/1976)) ([3388a6b](https://github.com/tolgee/tolgee-platform/commit/3388a6bd828f1ceb47e4ba59948c56c76a0c3935))

## [3.35.5](https://github.com/tolgee/tolgee-platform/compare/v3.35.4...v3.35.5) (2023-10-27)


### Bug Fixes

* **oauth2:** generate valid auth url when auth url already contains query params ([#1956](https://github.com/tolgee/tolgee-platform/issues/1956)) ([34edf0b](https://github.com/tolgee/tolgee-platform/commit/34edf0bd196ac08fd5a110339ce69bef33af8d3a))

## [3.35.4](https://github.com/tolgee/tolgee-platform/compare/v3.35.3...v3.35.4) (2023-10-25)


### Bug Fixes

* Allow API access to specific project management endpoints ([#1971](https://github.com/tolgee/tolgee-platform/issues/1971)) ([a9eae7f](https://github.com/tolgee/tolgee-platform/commit/a9eae7f043b3701279448454f9be57d8ee84bbcc))

## [3.35.3](https://github.com/tolgee/tolgee-platform/compare/v3.35.2...v3.35.3) (2023-10-23)


### Bug Fixes

* favicon color issue ([#1967](https://github.com/tolgee/tolgee-platform/issues/1967)) ([115836b](https://github.com/tolgee/tolgee-platform/commit/115836b42a21390fa71fa5c38a8580ff1d76e2a2))

## [3.35.2](https://github.com/tolgee/tolgee-platform/compare/v3.35.1...v3.35.2) (2023-10-23)


### Bug Fixes

* color issues ([c628755](https://github.com/tolgee/tolgee-platform/commit/c62875554b12e4121f8b4d05ad9e7b66187d6bd4))

## [3.35.1](https://github.com/tolgee/tolgee-platform/compare/v3.35.0...v3.35.1) (2023-10-20)


### Bug Fixes

* prevent out of credits error, before data are loaded ([#1964](https://github.com/tolgee/tolgee-platform/issues/1964)) ([e6c544c](https://github.com/tolgee/tolgee-platform/commit/e6c544c6dcd92add5f35b8d7b6bc5530e335d732))

# [3.35.0](https://github.com/tolgee/tolgee-platform/compare/v3.34.0...v3.35.0) (2023-10-20)


### Features

* new color scheme ([#1958](https://github.com/tolgee/tolgee-platform/issues/1958)) ([c0ae3ad](https://github.com/tolgee/tolgee-platform/commit/c0ae3ad703606d8a08b79ef6866280ac763c0420))

# [3.34.0](https://github.com/tolgee/tolgee-platform/compare/v3.33.0...v3.34.0) (2023-10-19)


### Features

* improve out of credits error ([#1962](https://github.com/tolgee/tolgee-platform/issues/1962)) ([e47cd70](https://github.com/tolgee/tolgee-platform/commit/e47cd7062e321b824c2bd9e3a118fa5d1dd0cb0c))

# [3.33.0](https://github.com/tolgee/tolgee-platform/compare/v3.32.3...v3.33.0) (2023-10-16)


### Features

* add danish locale ([#1952](https://github.com/tolgee/tolgee-platform/issues/1952)) ([359c189](https://github.com/tolgee/tolgee-platform/commit/359c189aab30cb960e124bc505ec56bd7d58939a))

## [3.32.3](https://github.com/tolgee/tolgee-platform/compare/v3.32.2...v3.32.3) (2023-10-15)


### Bug Fixes

* Trying to open session when retrieving scopes from cache ([#1951](https://github.com/tolgee/tolgee-platform/issues/1951)) ([083b038](https://github.com/tolgee/tolgee-platform/commit/083b03889aabf1393894bdd7e5d39444707f3d44))

## [3.32.2](https://github.com/tolgee/tolgee-platform/compare/v3.32.1...v3.32.2) (2023-10-15)


### Bug Fixes

* Disable Translation Suggestion response buffering for nginx ([#1928](https://github.com/tolgee/tolgee-platform/issues/1928)) ([d4f0e02](https://github.com/tolgee/tolgee-platform/commit/d4f0e026646b5adf1dda5e5447dcc912e8839d65))
* hacky fix for connection leaks caused by OSIV ([#1948](https://github.com/tolgee/tolgee-platform/issues/1948)) ([073683a](https://github.com/tolgee/tolgee-platform/commit/073683a77fe69b2616f8766c0d09a4db50492008))
* mt language settings validation ([#1932](https://github.com/tolgee/tolgee-platform/issues/1932)) ([8c8733b](https://github.com/tolgee/tolgee-platform/commit/8c8733b3053fc330bf674324d47053d552fd0ca2))
* Remove multiple redisson versions ([#1949](https://github.com/tolgee/tolgee-platform/issues/1949)) ([d7091dd](https://github.com/tolgee/tolgee-platform/commit/d7091dd6188eb71c84f96d092292dacafcf3417a))

## [3.32.1](https://github.com/tolgee/tolgee-platform/compare/v3.32.0...v3.32.1) (2023-10-06)


### Bug Fixes

* handle RedisException gracefully when retrieving cached data ([#1934](https://github.com/tolgee/tolgee-platform/issues/1934)) ([29bb9fc](https://github.com/tolgee/tolgee-platform/commit/29bb9fc808664ee3aa4b528f1eec99c1568abdf7))

# [3.32.0](https://github.com/tolgee/tolgee-platform/compare/v3.31.0...v3.32.0) (2023-10-03)


### Features

* platform security enhancements ([#1887](https://github.com/tolgee/tolgee-platform/issues/1887)) ([090bbbb](https://github.com/tolgee/tolgee-platform/commit/090bbbbe84dec73a187e87d3c3add562158dd684))

# [3.31.0](https://github.com/tolgee/tolgee-platform/compare/v3.30.1...v3.31.0) (2023-10-03)


### Features

* add formality announcement ([#1927](https://github.com/tolgee/tolgee-platform/issues/1927)) ([e4411c3](https://github.com/tolgee/tolgee-platform/commit/e4411c33075a67d17742b94771a99423bdaed562))

## [3.30.1](https://github.com/tolgee/tolgee-platform/compare/v3.30.0...v3.30.1) (2023-10-02)


### Bug Fixes

* Add Transfer-Encoding debug logging ([#1923](https://github.com/tolgee/tolgee-platform/issues/1923)) ([6aa6b2c](https://github.com/tolgee/tolgee-platform/commit/6aa6b2c8310c155c10cf9e60b4c027aee80e1cd8))
* Blank key import results in 500 ([#1911](https://github.com/tolgee/tolgee-platform/issues/1911)) ([9cdb89c](https://github.com/tolgee/tolgee-platform/commit/9cdb89c1610d242383194530ed2a6ddd0542a1a6))
* Client abort exception handling ([#1919](https://github.com/tolgee/tolgee-platform/issues/1919)) ([ca4b4ad](https://github.com/tolgee/tolgee-platform/commit/ca4b4ad83dca8aedd2ea9a8839ceed899175c6c9))

# [3.30.0](https://github.com/tolgee/tolgee-platform/compare/v3.29.6...v3.30.0) (2023-09-27)


### Features

* Add formality, improve language settings ([#1895](https://github.com/tolgee/tolgee-platform/issues/1895)) ([2e0decc](https://github.com/tolgee/tolgee-platform/commit/2e0deccf1f1e1973551206da9bc59663f75e24a1))

## [3.29.6](https://github.com/tolgee/tolgee-platform/compare/v3.29.5...v3.29.6) (2023-09-25)


### Bug Fixes

* members edit when no auth mode ([#1912](https://github.com/tolgee/tolgee-platform/issues/1912)) ([2441fdf](https://github.com/tolgee/tolgee-platform/commit/2441fdf0d9eb183193c0c15c12287e7f1eb793ca))

## [3.29.5](https://github.com/tolgee/tolgee-platform/compare/v3.29.4...v3.29.5) (2023-09-20)


### Bug Fixes

* Error message conversion issues ([#1907](https://github.com/tolgee/tolgee-platform/issues/1907)) ([7b2713c](https://github.com/tolgee/tolgee-platform/commit/7b2713c689d6aa36dd49556bed9b22c4289ab693))

## [3.29.4](https://github.com/tolgee/tolgee-platform/compare/v3.29.3...v3.29.4) (2023-09-13)


### Bug Fixes

* Project with context deletion ([#1906](https://github.com/tolgee/tolgee-platform/issues/1906)) ([36b10f5](https://github.com/tolgee/tolgee-platform/commit/36b10f5552c02d2e89b18a640c8468387a94cfff))

## [3.29.3](https://github.com/tolgee/tolgee-platform/compare/v3.29.2...v3.29.3) (2023-09-08)


### Bug Fixes

* null errors in activity and translation view ([#1899](https://github.com/tolgee/tolgee-platform/issues/1899)) ([e7fbe1c](https://github.com/tolgee/tolgee-platform/commit/e7fbe1c1787f3aaacbe59c436275be6d8a239d8b))

## [3.29.2](https://github.com/tolgee/tolgee-platform/compare/v3.29.1...v3.29.2) (2023-09-07)


### Bug Fixes

* sanitize project/org name in invitation emails ([#1898](https://github.com/tolgee/tolgee-platform/issues/1898)) ([bab718b](https://github.com/tolgee/tolgee-platform/commit/bab718b1c9b3e90327bfb10d27b9799996e5c35b))

## [3.29.1](https://github.com/tolgee/tolgee-platform/compare/v3.29.0...v3.29.1) (2023-08-31)


### Bug Fixes

* StackOverflowError in bigmeta & validate keys import ([#1882](https://github.com/tolgee/tolgee-platform/issues/1882)) ([c52edda](https://github.com/tolgee/tolgee-platform/commit/c52eddabb87199f845b0812c0cb56d006490998b))

# [3.29.0](https://github.com/tolgee/tolgee-platform/compare/v3.28.3...v3.29.0) (2023-08-30)


### Features

* Announcement banner on top of the app ([#1875](https://github.com/tolgee/tolgee-platform/issues/1875)) ([f3556e7](https://github.com/tolgee/tolgee-platform/commit/f3556e77e7cce78226043d525589dad9a65b3db6))

## [3.28.3](https://github.com/tolgee/tolgee-platform/compare/v3.28.2...v3.28.3) (2023-08-28)


### Bug Fixes

* Debug log transaction isolation when setting API key ([#1880](https://github.com/tolgee/tolgee-platform/issues/1880)) ([1a9acc9](https://github.com/tolgee/tolgee-platform/commit/1a9acc96fc77c318142677395d9d0cbe124a527a))

## [3.28.2](https://github.com/tolgee/tolgee-platform/compare/v3.28.1...v3.28.2) (2023-08-28)


### Bug Fixes

* revoke scopes to API keys if they've been revoked to the user ([#1877](https://github.com/tolgee/tolgee-platform/issues/1877)) ([8c3e63a](https://github.com/tolgee/tolgee-platform/commit/8c3e63a66f2769c517ba7f1cb541bdc02e83ad28))

## [3.28.1](https://github.com/tolgee/tolgee-platform/compare/v3.28.0...v3.28.1) (2023-08-22)


### Bug Fixes

* Clean job queue using scheduled task ([#1873](https://github.com/tolgee/tolgee-platform/issues/1873)) ([dd0fe83](https://github.com/tolgee/tolgee-platform/commit/dd0fe83deb36364a0687df65c25f6f40abaffaa0))

# [3.28.0](https://github.com/tolgee/tolgee-platform/compare/v3.27.0...v3.28.0) (2023-08-21)


### Features

* use scopes hierarchy for api key modal ([#1870](https://github.com/tolgee/tolgee-platform/issues/1870)) ([86d1f1f](https://github.com/tolgee/tolgee-platform/commit/86d1f1f7514cea1c857fc33ebc2ebe855dafec95))

# [3.27.0](https://github.com/tolgee/tolgee-platform/compare/v3.26.6...v3.27.0) (2023-08-21)


### Features

* improve error and loading handling ([#1869](https://github.com/tolgee/tolgee-platform/issues/1869)) ([980ed6e](https://github.com/tolgee/tolgee-platform/commit/980ed6e959b31fc658bcb76f0ee2b7af69ffa89c))

## [3.26.6](https://github.com/tolgee/tolgee-platform/compare/v3.26.5...v3.26.6) (2023-08-17)


### Bug Fixes

* The spending limit exception messages ([#1868](https://github.com/tolgee/tolgee-platform/issues/1868)) ([0a2d171](https://github.com/tolgee/tolgee-platform/commit/0a2d171be02d5327d95a9da1213525f0e10e0d1b))

## [3.26.5](https://github.com/tolgee/tolgee-platform/compare/v3.26.4...v3.26.5) (2023-08-17)


### Bug Fixes

* Translation limit catching, fíxes & expose hikaricp metrics ([#1867](https://github.com/tolgee/tolgee-platform/issues/1867)) ([8159886](https://github.com/tolgee/tolgee-platform/commit/81598868879757de7b4267bb723c2bd5b247a638))

## [3.26.4](https://github.com/tolgee/tolgee-platform/compare/v3.26.3...v3.26.4) (2023-08-15)


### Bug Fixes

* make autoTranslate more reliable in tests ([#1865](https://github.com/tolgee/tolgee-platform/issues/1865)) ([4ef6368](https://github.com/tolgee/tolgee-platform/commit/4ef6368b1b684556f271aff1eee126ba7eb21a4a))

## [3.26.3](https://github.com/tolgee/tolgee-platform/compare/v3.26.2...v3.26.3) (2023-08-15)


### Bug Fixes

* Batch operations fixes ([dcbd4d2](https://github.com/tolgee/tolgee-platform/commit/dcbd4d2f3a56a800a1dce919d0cb21dc16bb4e86))

## [3.26.2](https://github.com/tolgee/tolgee-platform/compare/v3.26.1...v3.26.2) (2023-08-14)


### Bug Fixes

* Batch operation fixes ([#1863](https://github.com/tolgee/tolgee-platform/issues/1863)) ([3387183](https://github.com/tolgee/tolgee-platform/commit/338718387c84ad94c9d6caaba604568043731407))

## [3.26.1](https://github.com/tolgee/tolgee-platform/compare/v3.26.0...v3.26.1) (2023-08-11)


### Bug Fixes

* Activity Error handling ([#1854](https://github.com/tolgee/tolgee-platform/issues/1854)) ([6f8637d](https://github.com/tolgee/tolgee-platform/commit/6f8637dd6c5a6bb44af7431a4a57ec5d5bbb9ada))
* Ignore checksum for re-formatted schema SQL change sets ([#1856](https://github.com/tolgee/tolgee-platform/issues/1856)) ([4d4a55c](https://github.com/tolgee/tolgee-platform/commit/4d4a55ce80c86b032350581b2b16db3b0750b3c7))
* Set default instance batch concurrency to 1 ([#1857](https://github.com/tolgee/tolgee-platform/issues/1857)) ([d28f705](https://github.com/tolgee/tolgee-platform/commit/d28f705552cb155fa42fff46fc414c5f76ce337b))

# [3.26.0](https://github.com/tolgee/tolgee-platform/compare/v3.25.4...v3.26.0) (2023-08-10)


### Features

* Batch operations ([#1793](https://github.com/tolgee/tolgee-platform/issues/1793)) ([d54a56b](https://github.com/tolgee/tolgee-platform/commit/d54a56bc44ee83d516db9d356a75281b2eb3ed77))

## [3.25.4](https://github.com/tolgee/tolgee-platform/compare/v3.25.3...v3.25.4) (2023-08-08)


### Bug Fixes

* Missing crypto.randomUUID() ([#1849](https://github.com/tolgee/tolgee-platform/issues/1849)) ([4dcd435](https://github.com/tolgee/tolgee-platform/commit/4dcd4350cb1600c4f0979e4f4ee55383dfae381e))

## [3.25.3](https://github.com/tolgee/tolgee-platform/compare/v3.25.2...v3.25.3) (2023-08-07)


### Bug Fixes

* swapped description ([#1845](https://github.com/tolgee/tolgee-platform/issues/1845)) ([f2eeed9](https://github.com/tolgee/tolgee-platform/commit/f2eeed9dd20c953dcce7b86f40d972d6831a387b))

## [3.25.2](https://github.com/tolgee/tolgee-platform/compare/v3.25.1...v3.25.2) (2023-08-03)


### Bug Fixes

* Update ordering of MT providers in Editor ([#1843](https://github.com/tolgee/tolgee-platform/issues/1843)) ([4a73210](https://github.com/tolgee/tolgee-platform/commit/4a732100c03c99eb6e9ea2feaa2288af76387bf2))

## [3.25.1](https://github.com/tolgee/tolgee-platform/compare/v3.25.0...v3.25.1) (2023-08-03)


### Bug Fixes

* Update redisson ([#1842](https://github.com/tolgee/tolgee-platform/issues/1842)) ([8bb5248](https://github.com/tolgee/tolgee-platform/commit/8bb5248b6c3c26738d50c38979df46e61a79bbab))

# [3.25.0](https://github.com/tolgee/tolgee-platform/compare/v3.24.1...v3.25.0) (2023-08-02)


### Bug Fixes

* Update ordering of MT providers ([#1841](https://github.com/tolgee/tolgee-platform/issues/1841)) ([2744fe4](https://github.com/tolgee/tolgee-platform/commit/2744fe481c0f5fd62c8df28e87306dc88ed987bb))


### Features

* add state param to oauth calls ([#1832](https://github.com/tolgee/tolgee-platform/issues/1832)) ([b9ac361](https://github.com/tolgee/tolgee-platform/commit/b9ac361b620b069829d6e63f818d024defef8a0a))

## [3.24.1](https://github.com/tolgee/tolgee-platform/compare/v3.24.0...v3.24.1) (2023-07-26)


### Bug Fixes

* Sign up reporting permission error ([#1825](https://github.com/tolgee/tolgee-platform/issues/1825)) ([af1dad9](https://github.com/tolgee/tolgee-platform/commit/af1dad9d8c0dfc2a813c4b144c135217482ab387))

# [3.24.0](https://github.com/tolgee/tolgee-platform/compare/v3.23.4...v3.24.0) (2023-07-24)


### Bug Fixes

* Remove Telemetry from e2e tests ([#1822](https://github.com/tolgee/tolgee-platform/issues/1822)) ([e47b4e5](https://github.com/tolgee/tolgee-platform/commit/e47b4e5fdebb94dfbdce8c16a52656ab85cef9f3))


### Features

* billing plans ui ([#1749](https://github.com/tolgee/tolgee-platform/issues/1749)) ([d84b1bc](https://github.com/tolgee/tolgee-platform/commit/d84b1bc9bcad41f208201c1863e9e8917a72a2aa))

## [3.23.4](https://github.com/tolgee/tolgee-platform/compare/v3.23.3...v3.23.4) (2023-07-22)


### Bug Fixes

* Estimated usage caching fixes & testing ([#1821](https://github.com/tolgee/tolgee-platform/issues/1821)) ([0f7b17a](https://github.com/tolgee/tolgee-platform/commit/0f7b17a056ef69fe714ee5ccbd82ed6b423831bb))

## [3.23.3](https://github.com/tolgee/tolgee-platform/compare/v3.23.2...v3.23.3) (2023-07-22)


### Bug Fixes

* Cache Mt Credits estimated costs ([#1820](https://github.com/tolgee/tolgee-platform/issues/1820)) ([03b3b66](https://github.com/tolgee/tolgee-platform/commit/03b3b6655a2fa66eda56938e35c738fd44daadcb))

## [3.23.2](https://github.com/tolgee/tolgee-platform/compare/v3.23.1...v3.23.2) (2023-07-21)


### Bug Fixes

* MT Credit consumption when 0 balance ([#1819](https://github.com/tolgee/tolgee-platform/issues/1819)) ([cc6b6cb](https://github.com/tolgee/tolgee-platform/commit/cc6b6cb9962a0f97a9a73e62806d4ae0adc02b52))

## [3.23.1](https://github.com/tolgee/tolgee-platform/compare/v3.23.0...v3.23.1) (2023-07-21)


### Bug Fixes

* Disable importing with any project permission ([#1818](https://github.com/tolgee/tolgee-platform/issues/1818)) ([4776cba](https://github.com/tolgee/tolgee-platform/commit/4776cba67e7bb8c1b0259376e3e5fa3bb46e45c7))
* Report sign up page opened ([#1817](https://github.com/tolgee/tolgee-platform/issues/1817)) ([02f04bb](https://github.com/tolgee/tolgee-platform/commit/02f04bbb0a710132cfcfcc6b5cf29131d6c85e87))

# [3.23.0](https://github.com/tolgee/tolgee-platform/compare/v3.22.0...v3.23.0) (2023-07-20)


### Features

* Add telemetry collection ([#1814](https://github.com/tolgee/tolgee-platform/issues/1814)) ([40d130d](https://github.com/tolgee/tolgee-platform/commit/40d130ddc4de0996f6e06fc368976bd23592ca4f))

# [3.22.0](https://github.com/tolgee/tolgee-platform/compare/v3.21.1...v3.22.0) (2023-07-19)


### Bug Fixes

* Incorrect integrations docs links ([#1810](https://github.com/tolgee/tolgee-platform/issues/1810)) ([6dde2bc](https://github.com/tolgee/tolgee-platform/commit/6dde2bc3c3f347bc6780e6bfa4c753c5d428ec6d))
* Update Tolgee MT engine name ([#1813](https://github.com/tolgee/tolgee-platform/issues/1813)) ([f6a9de1](https://github.com/tolgee/tolgee-platform/commit/f6a9de18bccf3d48a09341cdfbe18e1578a009da))


### Features

* Documentation for the Unreal Engine integration  ([#1742](https://github.com/tolgee/tolgee-platform/issues/1742)) ([2217a0c](https://github.com/tolgee/tolgee-platform/commit/2217a0c81c146219bb4bdb2aa6e2f2f9d7ac5eaf))

## [3.21.1](https://github.com/tolgee/tolgee-platform/compare/v3.21.0...v3.21.1) (2023-07-17)


### Bug Fixes

* Cors error when PUT request ([#1806](https://github.com/tolgee/tolgee-platform/issues/1806)) ([de2c231](https://github.com/tolgee/tolgee-platform/commit/de2c23161a5b7e70955de631865b8a116fbd9e67))

# [3.21.0](https://github.com/tolgee/tolgee-platform/compare/v3.20.7...v3.21.0) (2023-07-13)


### Bug Fixes

* prevent unsaved changes loss ([#1786](https://github.com/tolgee/tolgee-platform/issues/1786)) ([02b6808](https://github.com/tolgee/tolgee-platform/commit/02b6808d243bae09804521b6fea068983441b52f))


### Features

* PostHog integration ([#1788](https://github.com/tolgee/tolgee-platform/issues/1788)) ([a006016](https://github.com/tolgee/tolgee-platform/commit/a00601699b242d121d09aa582b85b60f34ae6631))

## [3.20.7](https://github.com/tolgee/tolgee-platform/compare/v3.20.6...v3.20.7) (2023-07-04)


### Bug Fixes

* websocket delete all error + translation tools error ([#1770](https://github.com/tolgee/tolgee-platform/issues/1770)) ([5521af9](https://github.com/tolgee/tolgee-platform/commit/5521af9fbe9eacbcdd4037b47eae9d6b63b638e4))

## [3.20.6](https://github.com/tolgee/tolgee-platform/compare/v3.20.5...v3.20.6) (2023-06-28)


### Bug Fixes

* Import collision handling ([#1768](https://github.com/tolgee/tolgee-platform/issues/1768)) ([33a05a7](https://github.com/tolgee/tolgee-platform/commit/33a05a759026cad186a0b432eaa6fa78cfb7cb08))

## [3.20.5](https://github.com/tolgee/tolgee-platform/compare/v3.20.4...v3.20.5) (2023-06-26)


### Bug Fixes

* Fix 500 with PAT token to project endpoints without projectId ([#1760](https://github.com/tolgee/tolgee-platform/issues/1760)) ([891c8bc](https://github.com/tolgee/tolgee-platform/commit/891c8bcd5f4e434db49ee212f20ee8513f473e88))
* Set translation to UNTRANSLATED state when null or empty value ([#1767](https://github.com/tolgee/tolgee-platform/issues/1767)) ([37de81b](https://github.com/tolgee/tolgee-platform/commit/37de81b3194a6b8cb8fe1d034c563a290313d93c))

## [3.20.4](https://github.com/tolgee/tolgee-platform/compare/v3.20.3...v3.20.4) (2023-06-26)


### Bug Fixes

* Angular step by step guide link ([#1766](https://github.com/tolgee/tolgee-platform/issues/1766)) ([c4ee209](https://github.com/tolgee/tolgee-platform/commit/c4ee2097c7d318ac1acf96ac7d297ac9b26aa053))
* Key complex edit should return 400 on limit exceeded ([#1765](https://github.com/tolgee/tolgee-platform/issues/1765)) ([8f794b2](https://github.com/tolgee/tolgee-platform/commit/8f794b2a7b34aac1e7579cdc5ca63b183c12be37))

## [3.20.3](https://github.com/tolgee/tolgee-platform/compare/v3.20.2...v3.20.3) (2023-06-22)


### Bug Fixes

* update tolgee SDK ([#1763](https://github.com/tolgee/tolgee-platform/issues/1763)) ([aabe6ec](https://github.com/tolgee/tolgee-platform/commit/aabe6ec8fb3645e3e4328dc2d443928cb0e4b104))

## [3.20.2](https://github.com/tolgee/tolgee-platform/compare/v3.20.1...v3.20.2) (2023-06-22)


### Bug Fixes

* tolgee translator issues ([#1761](https://github.com/tolgee/tolgee-platform/issues/1761)) ([b97d349](https://github.com/tolgee/tolgee-platform/commit/b97d34941afd8f6f488b8d91cf67bf7a737d64be))

## [3.20.1](https://github.com/tolgee/tolgee-platform/compare/v3.20.0...v3.20.1) (2023-06-21)


### Bug Fixes

* Remove credit balance from language view ([#1758](https://github.com/tolgee/tolgee-platform/issues/1758)) ([4b395f3](https://github.com/tolgee/tolgee-platform/commit/4b395f31cfd045066ddd138674395419c212be46))

# [3.20.0](https://github.com/tolgee/tolgee-platform/compare/v3.19.0...v3.20.0) (2023-06-20)


### Features

* Tolgee translator integration ([#1741](https://github.com/tolgee/tolgee-platform/issues/1741)) ([09a7ab2](https://github.com/tolgee/tolgee-platform/commit/09a7ab2675b6e43a980019efdf3f554322003bfe))

# [3.19.0](https://github.com/tolgee/tolgee-platform/compare/v3.18.2...v3.19.0) (2023-06-14)


### Features

* Configuration docs endpoint ([#1734](https://github.com/tolgee/tolgee-platform/issues/1734)) ([a5e8d6c](https://github.com/tolgee/tolgee-platform/commit/a5e8d6c023b59607cdf9d00c47b34ee801469c44))

## [3.18.2](https://github.com/tolgee/tolgee-platform/compare/v3.18.1...v3.18.2) (2023-06-13)


### Bug Fixes

* Version Provider (Closes [#1750](https://github.com/tolgee/tolgee-platform/issues/1750)) ([#1755](https://github.com/tolgee/tolgee-platform/issues/1755)) ([33f972c](https://github.com/tolgee/tolgee-platform/commit/33f972c527e6c33717a37a4626c43e68acd62404))

## [3.18.1](https://github.com/tolgee/tolgee-platform/compare/v3.18.0...v3.18.1) (2023-06-13)


### Bug Fixes

* AWS S3 endpoint configuration backward compatibility ([#1753](https://github.com/tolgee/tolgee-platform/issues/1753)) ([b5b81b5](https://github.com/tolgee/tolgee-platform/commit/b5b81b586954f0f3d8457228863bf155b861f6ae))

# [3.18.0](https://github.com/tolgee/tolgee-platform/compare/v3.17.0...v3.18.0) (2023-06-09)


### Bug Fixes

* Unresolved comments filtering issues ([#1747](https://github.com/tolgee/tolgee-platform/issues/1747)) ([56c93b1](https://github.com/tolgee/tolgee-platform/commit/56c93b16b4c523b0684b844f5463ed5997cb2b8b)), closes [tolgee/tolgee-platform#1738](https://github.com/tolgee/tolgee-platform/issues/1738)


### Features

* Add STS dependency so that web identity token authentication works ([#1746](https://github.com/tolgee/tolgee-platform/issues/1746)) ([6568487](https://github.com/tolgee/tolgee-platform/commit/6568487463c513aadbaa705fa527d8c77f896197)), closes [#1614](https://github.com/tolgee/tolgee-platform/issues/1614) [#1271](https://github.com/tolgee/tolgee-platform/issues/1271)

# [3.17.0](https://github.com/tolgee/tolgee-platform/compare/v3.16.2...v3.17.0) (2023-06-07)


### Features

* Update to AWS SDK v2 ([#1614](https://github.com/tolgee/tolgee-platform/issues/1614)) ([dccdda1](https://github.com/tolgee/tolgee-platform/commit/dccdda1e99f6f4d78fe9714f8b8a20f47f76f54c)), closes [#1271](https://github.com/tolgee/tolgee-platform/issues/1271)

## [3.16.2](https://github.com/tolgee/tolgee-platform/compare/v3.16.1...v3.16.2) (2023-06-01)


### Bug Fixes

* Gracefully handle MissingServletRequestPartException ([#1740](https://github.com/tolgee/tolgee-platform/issues/1740)) ([87b7c2b](https://github.com/tolgee/tolgee-platform/commit/87b7c2b5b57bd562e5974afd724e517998003aeb))

## [3.16.1](https://github.com/tolgee/tolgee-platform/compare/v3.16.0...v3.16.1) (2023-05-30)


### Bug Fixes

* Even better performance of query with namespace filter ([#1738](https://github.com/tolgee/tolgee-platform/issues/1738)) ([01500a3](https://github.com/tolgee/tolgee-platform/commit/01500a37bfcda14f1eaa444aeda464b218734904))

# [3.16.0](https://github.com/tolgee/tolgee-platform/compare/v3.15.0...v3.16.0) (2023-05-29)


### Bug Fixes

* billing progress over color ([#1736](https://github.com/tolgee/tolgee-platform/issues/1736)) ([eb1d03b](https://github.com/tolgee/tolgee-platform/commit/eb1d03b2aa73137ea78786116f4f4deae34b2ba9))
* Performance of query with namespace filter on Postgres 15 with C… ([#1737](https://github.com/tolgee/tolgee-platform/issues/1737)) ([cb776f7](https://github.com/tolgee/tolgee-platform/commit/cb776f7f435d597b26e3f2ee9504153ac3be2acb))


### Features

* login view as split screen ([#1735](https://github.com/tolgee/tolgee-platform/issues/1735)) ([ed162f6](https://github.com/tolgee/tolgee-platform/commit/ed162f677ea314ae8b4b563b5910cfec9119e16e))

# [3.15.0](https://github.com/tolgee/tolgee-platform/compare/v3.14.3...v3.15.0) (2023-05-24)


### Bug Fixes

* improve billing critical indicator ([#1732](https://github.com/tolgee/tolgee-platform/issues/1732)) ([590a0a2](https://github.com/tolgee/tolgee-platform/commit/590a0a209ef9708b858743b1447789936a9f2340))


### Features

* new key discard confirmation ([#1731](https://github.com/tolgee/tolgee-platform/issues/1731)) ([5becb5d](https://github.com/tolgee/tolgee-platform/commit/5becb5d1a0d79f52b3895f90a72a8f88da2c1e24))

## [3.14.3](https://github.com/tolgee/tolgee-platform/compare/v3.14.2...v3.14.3) (2023-05-24)


### Bug Fixes

* admin view ([#1727](https://github.com/tolgee/tolgee-platform/issues/1727)) ([8f47b02](https://github.com/tolgee/tolgee-platform/commit/8f47b02219807b56a4b73012f17d9407a5ceb6ff))

## [3.14.2](https://github.com/tolgee/tolgee-platform/compare/v3.14.1...v3.14.2) (2023-05-22)


### Bug Fixes

* All languages should be exported by default ([#1728](https://github.com/tolgee/tolgee-platform/issues/1728)) ([25f21e5](https://github.com/tolgee/tolgee-platform/commit/25f21e5fdb624e8d6bb30395ca96d203e80e60c3))

## [3.14.1](https://github.com/tolgee/tolgee-platform/compare/v3.14.0...v3.14.1) (2023-05-21)


### Bug Fixes

* Correct price formatting in billing section ([06e5cb9](https://github.com/tolgee/tolgee-platform/commit/06e5cb91c5873da47d887a2abb80a0303567b68e))

# [3.14.0](https://github.com/tolgee/tolgee-platform/compare/v3.13.4...v3.14.0) (2023-05-20)


### Features

* Granular permissions, new pricing, self-hosted EE licensing ([#1726](https://github.com/tolgee/tolgee-platform/issues/1726)) ([7321f7e](https://github.com/tolgee/tolgee-platform/commit/7321f7e64433f5b859fe102e8564210e7c3e15df))

## [3.13.4](https://github.com/tolgee/tolgee-platform/compare/v3.13.3...v3.13.4) (2023-05-19)


### Bug Fixes

* Translation can get into untranslated state when it has value ([#1714](https://github.com/tolgee/tolgee-platform/issues/1714)) ([a701505](https://github.com/tolgee/tolgee-platform/commit/a701505d161e9cc99e6fc5cb248668571c4c14d8))

## [3.13.3](https://github.com/tolgee/tolgee-platform/compare/v3.13.2...v3.13.3) (2023-05-18)


### Bug Fixes

* ga4-tag ([d6d7fe5](https://github.com/tolgee/tolgee-platform/commit/d6d7fe5f3f4eb7fb9badf6715a0a59dc12845470))

## [3.13.2](https://github.com/tolgee/tolgee-platform/compare/v3.13.1...v3.13.2) (2023-05-12)


### Bug Fixes

* "Character I is neither a decimal digit number" (Closes [#1690](https://github.com/tolgee/tolgee-platform/issues/1690)) ([#1710](https://github.com/tolgee/tolgee-platform/issues/1710)) ([bd9fe87](https://github.com/tolgee/tolgee-platform/commit/bd9fe877ce18f1d5a6b9a0a1c7afb47077b2bb00))
* Google gtag ([ad653eb](https://github.com/tolgee/tolgee-platform/commit/ad653eb51bca6ef0b73278321f1f1716a369560f))
* Google gtag ([82a6bda](https://github.com/tolgee/tolgee-platform/commit/82a6bda4dba71cea4e0274c845d8067392e651b3))

## [3.13.1](https://github.com/tolgee/tolgee-platform/compare/v3.13.0...v3.13.1) (2023-05-09)


### Bug Fixes

* Fix "None of slaves were synced" error by updating Redisson ([de2be5c](https://github.com/tolgee/tolgee-platform/commit/de2be5c27ef1297e82b8f587f29aca5d94ea2dfc))

# [3.13.0](https://github.com/tolgee/tolgee-platform/compare/v3.12.7...v3.13.0) (2023-05-06)


### Features

* activity language distinction ([c6a5642](https://github.com/tolgee/tolgee-platform/commit/c6a5642e4f5e5129f8f13d25dbe5c9aa78e7117d))

## [3.12.7](https://github.com/tolgee/tolgee-platform/compare/v3.12.6...v3.12.7) (2023-05-03)


### Bug Fixes

* missing translation ([#1694](https://github.com/tolgee/tolgee-platform/issues/1694)) ([3cd887f](https://github.com/tolgee/tolgee-platform/commit/3cd887f50261c865688735761c44bd01df9669ad))

## [3.12.6](https://github.com/tolgee/tolgee-platform/compare/v3.12.5...v3.12.6) (2023-05-02)


### Bug Fixes

* Fix Sentry initialization error & proper masking ([06e97a1](https://github.com/tolgee/tolgee-platform/commit/06e97a198e123295260ce5019a4bab78b7cd6697))

## [3.12.5](https://github.com/tolgee/tolgee-platform/compare/v3.12.4...v3.12.5) (2023-04-28)


### Bug Fixes

* **ui:** case insensitive autocomplete ([#1670](https://github.com/tolgee/tolgee-platform/issues/1670)) ([#1688](https://github.com/tolgee/tolgee-platform/issues/1688)) ([1973906](https://github.com/tolgee/tolgee-platform/commit/1973906be54573d7664b430834f9a5f37da9daaf))

## [3.12.4](https://github.com/tolgee/tolgee-platform/compare/v3.12.3...v3.12.4) (2023-04-28)


### Bug Fixes

* Fix keys import with same tags ([39ba6f1](https://github.com/tolgee/tolgee-platform/commit/39ba6f196387132e800c2770a3de207c163d6716))

## [3.12.3](https://github.com/tolgee/tolgee-platform/compare/v3.12.2...v3.12.3) (2023-04-26)


### Bug Fixes

* Switch from open-replay to Sentry ([f127451](https://github.com/tolgee/tolgee-platform/commit/f1274517c3a6d69ebbc812828aeef9497feee065))

## [3.12.2](https://github.com/tolgee/tolgee-platform/compare/v3.12.1...v3.12.2) (2023-04-18)


### Bug Fixes

* export states translations ([#1668](https://github.com/tolgee/tolgee-platform/issues/1668)) ([9bc4747](https://github.com/tolgee/tolgee-platform/commit/9bc4747983d53693478b39cbc2578327f1125eff))

## [3.12.1](https://github.com/tolgee/tolgee-platform/compare/v3.12.0...v3.12.1) (2023-04-18)


### Bug Fixes

* translation tools prevent long urls ([#1665](https://github.com/tolgee/tolgee-platform/issues/1665)) ([531f2d2](https://github.com/tolgee/tolgee-platform/commit/531f2d290595cdb133c63b5d2cc49471b2d3697b))

# [3.12.0](https://github.com/tolgee/tolgee-platform/compare/v3.11.7...v3.12.0) (2023-04-18)


### Features

* support google analytics ([#1667](https://github.com/tolgee/tolgee-platform/issues/1667)) ([eb3dfe6](https://github.com/tolgee/tolgee-platform/commit/eb3dfe6d2efefcdaf62a01485fc30a7a0bae3dbc))

## [3.11.7](https://github.com/tolgee/tolgee-platform/compare/v3.11.6...v3.11.7) (2023-04-14)


### Bug Fixes

* Fix billing error messages ([#1657](https://github.com/tolgee/tolgee-platform/issues/1657)) ([758d71a](https://github.com/tolgee/tolgee-platform/commit/758d71a320e33d9ba55cfd622b058d68649bb80c))

## [3.11.6](https://github.com/tolgee/tolgee-platform/compare/v3.11.5...v3.11.6) (2023-04-04)


### Bug Fixes

* Complex Edit doesn't require translate edit permission (fixes [#1649](https://github.com/tolgee/tolgee-platform/issues/1649) ) and keys edit when tags empty array (fixes [#1643](https://github.com/tolgee/tolgee-platform/issues/1643)) ([#1650](https://github.com/tolgee/tolgee-platform/issues/1650)) ([b4e5406](https://github.com/tolgee/tolgee-platform/commit/b4e54061c83486d482438d1520c6556389c2cd36))

## [3.11.5](https://github.com/tolgee/tolgee-platform/compare/v3.11.4...v3.11.5) (2023-03-29)


### Bug Fixes

* OTP name contains double ending brackets ([#1645](https://github.com/tolgee/tolgee-platform/issues/1645)) ([7c521dc](https://github.com/tolgee/tolgee-platform/commit/7c521dcbfc9bbdec57a63a46603049db87e55ca9))

## [3.11.4](https://github.com/tolgee/tolgee-platform/compare/v3.11.3...v3.11.4) (2023-03-23)


### Bug Fixes

* Organization created on sign up when disabled ([#1635](https://github.com/tolgee/tolgee-platform/issues/1635)) ([d8d3600](https://github.com/tolgee/tolgee-platform/commit/d8d360015d32e4893a2dd9cfa48e018b965289c0))

## [3.11.3](https://github.com/tolgee/tolgee-platform/compare/v3.11.2...v3.11.3) (2023-03-23)


### Bug Fixes

* Keys Import > Error when no tags provided (fixes [#1637](https://github.com/tolgee/tolgee-platform/issues/1637)) ([#1640](https://github.com/tolgee/tolgee-platform/issues/1640)) ([5967ed8](https://github.com/tolgee/tolgee-platform/commit/5967ed8027afb6c460073cb2c34d972dd9e03ca5))

## [3.11.2](https://github.com/tolgee/tolgee-platform/compare/v3.11.1...v3.11.2) (2023-03-22)


### Bug Fixes

* update sdk ([#1638](https://github.com/tolgee/tolgee-platform/issues/1638)) ([e183fd5](https://github.com/tolgee/tolgee-platform/commit/e183fd5c205a0c6365df817abd23e66c69189717))

## [3.11.1](https://github.com/tolgee/tolgee-platform/compare/v3.11.0...v3.11.1) (2023-03-20)


### Bug Fixes

* Update Spring and Kotlin ([#1629](https://github.com/tolgee/tolgee-platform/issues/1629)) ([762da78](https://github.com/tolgee/tolgee-platform/commit/762da787433dd513d37e417327d4acc6ade58c7e))

# [3.11.0](https://github.com/tolgee/tolgee-platform/compare/v3.10.3...v3.11.0) (2023-03-17)


### Features

* Figma integration guide ([#1618](https://github.com/tolgee/tolgee-platform/issues/1618)) ([9d4bf72](https://github.com/tolgee/tolgee-platform/commit/9d4bf7289f866209a7dab0131a4f9631ce328aa2))

## [3.10.3](https://github.com/tolgee/tolgee-platform/compare/v3.10.2...v3.10.3) (2023-03-13)


### Performance Improvements

* Word count performance improvements ([#1626](https://github.com/tolgee/tolgee-platform/issues/1626)) ([8b2e6a4](https://github.com/tolgee/tolgee-platform/commit/8b2e6a47de8b15bfa54b3f8a29fc01e7527f0381))

## [3.10.2](https://github.com/tolgee/tolgee-platform/compare/v3.10.1...v3.10.2) (2023-03-13)


### Bug Fixes

* Unique index on tag table ([#1617](https://github.com/tolgee/tolgee-platform/issues/1617)) ([11b36f4](https://github.com/tolgee/tolgee-platform/commit/11b36f40636dacff05ee16819ece1bfa9b977bbf))

## [3.10.1](https://github.com/tolgee/tolgee-platform/compare/v3.10.0...v3.10.1) (2023-03-10)


### Bug Fixes

* update ssr integration guides ([#1620](https://github.com/tolgee/tolgee-platform/issues/1620)) ([f3719ae](https://github.com/tolgee/tolgee-platform/commit/f3719ae7e2cb5ddc0e9b410163eb02622ef0ab52))

# [3.10.0](https://github.com/tolgee/tolgee-platform/compare/v3.9.0...v3.10.0) (2023-03-10)


### Features

* **mt:** Baidu machine translation support ([#1606](https://github.com/tolgee/tolgee-platform/issues/1606)) ([34b69cb](https://github.com/tolgee/tolgee-platform/commit/34b69cb09eab58d07dc57122e141e28db1b9a31a))

# [3.9.0](https://github.com/tolgee/tolgee-platform/compare/v3.8.3...v3.9.0) (2023-03-07)


### Features

* Editor -> "Insert base text" button ([#1597](https://github.com/tolgee/tolgee-platform/issues/1597)) ([eb0b7d9](https://github.com/tolgee/tolgee-platform/commit/eb0b7d9f45d5e9c5b4eed6c10a6d8b0dd26dbf92))

## [3.8.3](https://github.com/tolgee/tolgee-platform/compare/v3.8.2...v3.8.3) (2023-03-07)


### Bug Fixes

* Error when screenshot text too long ([#1611](https://github.com/tolgee/tolgee-platform/issues/1611)) ([e4cd636](https://github.com/tolgee/tolgee-platform/commit/e4cd63644e2106c2a553a7268cf1b38705a33547))

## [3.8.2](https://github.com/tolgee/tolgee-platform/compare/v3.8.1...v3.8.2) (2023-03-05)


### Bug Fixes

* initial error not showing and only infinite loading ([#1605](https://github.com/tolgee/tolgee-platform/issues/1605)) ([ade4311](https://github.com/tolgee/tolgee-platform/commit/ade43111158fe907154f79e823f9e8f9a34af90e))

## [3.8.1](https://github.com/tolgee/tolgee-platform/compare/v3.8.0...v3.8.1) (2023-03-03)


### Bug Fixes

* Unable to upload screenshot from UI of Tolgee JS ([#1601](https://github.com/tolgee/tolgee-platform/issues/1601)) ([ed6d4ab](https://github.com/tolgee/tolgee-platform/commit/ed6d4ab3f633f3868d28ffdd026ae82562c346d5))

# [3.8.0](https://github.com/tolgee/tolgee-platform/compare/v3.7.2...v3.8.0) (2023-02-28)


### Bug Fixes

* Ignore commas in keyName filter ([#1586](https://github.com/tolgee/tolgee-platform/issues/1586)) ([eb38575](https://github.com/tolgee/tolgee-platform/commit/eb3857595924ab8502b6ef843bee0a0e2110cc99))
* Slow key search ([#1590](https://github.com/tolgee/tolgee-platform/issues/1590)) ([077fa57](https://github.com/tolgee/tolgee-platform/commit/077fa5775a3222a74f79c47563cb3fdda574bea4))


### Features

* Fixtures for Figma plugin ([#1511](https://github.com/tolgee/tolgee-platform/issues/1511)) ([4b6fe71](https://github.com/tolgee/tolgee-platform/commit/4b6fe71b7937732e034d5cfd77ec36c33e95114a))

## [3.7.2](https://github.com/tolgee/tolgee-platform/compare/v3.7.1...v3.7.2) (2023-02-24)


### Bug Fixes

* release with translations ([#1584](https://github.com/tolgee/tolgee-platform/issues/1584)) ([4eb0640](https://github.com/tolgee/tolgee-platform/commit/4eb064032b0b954f76f15329d1f87b3ce649715e))

## [3.7.1](https://github.com/tolgee/tolgee-platform/compare/v3.7.0...v3.7.1) (2023-02-24)


### Bug Fixes

* remove nested structure selector for xliff ([#1583](https://github.com/tolgee/tolgee-platform/issues/1583)) ([a3353d2](https://github.com/tolgee/tolgee-platform/commit/a3353d22aa773e91ba006cee46b152144c280299))

# [3.7.0](https://github.com/tolgee/tolgee-platform/compare/v3.6.1...v3.7.0) (2023-02-23)


### Bug Fixes

* cropped khmer when editting ([#1575](https://github.com/tolgee/tolgee-platform/issues/1575)) ([7321897](https://github.com/tolgee/tolgee-platform/commit/73218978d88a815670cd83f78cb101c1a1a7f4af))
* Links to the GitHub repo in README.md ([#1580](https://github.com/tolgee/tolgee-platform/issues/1580)) ([241f83e](https://github.com/tolgee/tolgee-platform/commit/241f83e58d4c5e1d711e10581ec3e7754c390f26))


### Features

* Keys import > import tags ([#1576](https://github.com/tolgee/tolgee-platform/issues/1576)) ([7993c20](https://github.com/tolgee/tolgee-platform/commit/7993c20a344b100ceebb0a7192a1aa73aaa62793))

## [3.6.1](https://github.com/tolgee/tolgee-platform/compare/v3.6.0...v3.6.1) (2023-02-17)


### Bug Fixes

* some typos in swagger documentation. ([6fe145b](https://github.com/tolgee/tolgee-platform/commit/6fe145bb554f8244a3abaad93ad7ba2946cb1a42))

# [3.6.0](https://github.com/tolgee/tolgee-platform/compare/v3.5.1...v3.6.0) (2023-02-16)


### Bug Fixes

* New translations are outdated ([#1555](https://github.com/tolgee/tolgee-platform/issues/1555)) ([4b06a17](https://github.com/tolgee/tolgee-platform/commit/4b06a17aa2193f225386e06975c91584198137dd))


### Features

* ignore ICU tags in translations editor ([#1562](https://github.com/tolgee/tolgee-platform/issues/1562)) ([f2d5b42](https://github.com/tolgee/tolgee-platform/commit/f2d5b427abe0933fd8e5ceaab5db573cc85ae87c))

## [3.5.1](https://github.com/tolgee/tolgee-platform/compare/v3.5.0...v3.5.1) (2023-02-10)


### Bug Fixes

* Fix the test ([28e199d](https://github.com/tolgee/tolgee-platform/commit/28e199da56b20f7b09f5cdf3f19527522bd55de4))
* Fix the test ([16f8cc5](https://github.com/tolgee/tolgee-platform/commit/16f8cc5f859a5a7c62162ce86c30f94ac1bbdaa5))
* Tgpak test retry ([824db20](https://github.com/tolgee/tolgee-platform/commit/824db20c5558b00950e858933953ed260a2b52a3))


### Performance Improvements

* Import deletion performance ([929f978](https://github.com/tolgee/tolgee-platform/commit/929f9785ca4f10737ba6d8c97aacd2d27de6827e))

# [3.5.0](https://github.com/tolgee/tolgee-platform/compare/v3.4.1...v3.5.0) (2023-02-06)


### Features

* Oudated translation indication ([#1533](https://github.com/tolgee/tolgee-platform/issues/1533)) ([c8df0b4](https://github.com/tolgee/tolgee-platform/commit/c8df0b4b25bfbbae986cff31a4967bd7f93fd6ea))

## [3.4.1](https://github.com/tolgee/tolgee-platform/compare/v3.4.0...v3.4.1) (2023-02-03)


### Bug Fixes

* Check for empty namespace in complex-update endpoint ([#1531](https://github.com/tolgee/tolgee-platform/issues/1531)) ([010184a](https://github.com/tolgee/tolgee-platform/commit/010184a59be8cb8ea80e138b8bb39a3afb201ef0)), closes [#1520](https://github.com/tolgee/tolgee-platform/issues/1520)

# [3.4.0](https://github.com/tolgee/tolgee-platform/compare/v3.3.4...v3.4.0) (2023-02-03)


### Features

* Add all keys endpoint ([c186d40](https://github.com/tolgee/tolgee-platform/commit/c186d40f346b00f4301bb9c07fa7528c18e34735))

## [3.3.4](https://github.com/tolgee/tolgee-platform/compare/v3.3.3...v3.3.4) (2023-01-31)


### Bug Fixes

* update tolgee sdk ([#1527](https://github.com/tolgee/tolgee-platform/issues/1527)) ([9d7a956](https://github.com/tolgee/tolgee-platform/commit/9d7a95633f3072a76e2bd72a74645b7b4ddf50fb))

## [3.3.3](https://github.com/tolgee/tolgee-platform/compare/v3.3.2...v3.3.3) (2023-01-31)


### Bug Fixes

* Import failure when multiple keys are present for a new namespace ([#1525](https://github.com/tolgee/tolgee-platform/issues/1525)) ([4c49a82](https://github.com/tolgee/tolgee-platform/commit/4c49a823a14289a23445aeccfed906788b175774))

## [3.3.2](https://github.com/tolgee/tolgee-platform/compare/v3.3.1...v3.3.2) (2023-01-30)


### Bug Fixes

* Dev Tools endpoint nesting issues ([#1523](https://github.com/tolgee/tolgee-platform/issues/1523)) ([74a102c](https://github.com/tolgee/tolgee-platform/commit/74a102c51ef432a957e04daaaef097342ace9533))

## [3.3.1](https://github.com/tolgee/tolgee-platform/compare/v3.3.0...v3.3.1) (2023-01-26)


### Bug Fixes

* Import deletion throws 500 ([#1518](https://github.com/tolgee/tolgee-platform/issues/1518)) ([a73c4dc](https://github.com/tolgee/tolgee-platform/commit/a73c4dc231adb51c6033e78dcc332fb6954237bb))

# [3.3.0](https://github.com/tolgee/tolgee-platform/compare/v3.2.3...v3.3.0) (2023-01-23)


### Features

* fix signup error view ([#1514](https://github.com/tolgee/tolgee-platform/issues/1514)) ([11bd00b](https://github.com/tolgee/tolgee-platform/commit/11bd00ba78b8054cdc3473fa969cc856036f621d))

## [3.2.3](https://github.com/tolgee/tolgee-platform/compare/v3.2.2...v3.2.3) (2023-01-21)


### Bug Fixes

* Startup import base language ([#1512](https://github.com/tolgee/tolgee-platform/issues/1512)) ([8be6f72](https://github.com/tolgee/tolgee-platform/commit/8be6f726757c7ade39e3c9c97e47062c990a1e04))

## [3.2.2](https://github.com/tolgee/tolgee-platform/compare/v3.2.1...v3.2.2) (2023-01-18)


### Bug Fixes

* vanilla guide ([#1508](https://github.com/tolgee/tolgee-platform/issues/1508)) ([f511074](https://github.com/tolgee/tolgee-platform/commit/f5110743acf2c0edcb1f26e46af702e622dfe4c2))

## [3.2.1](https://github.com/tolgee/tolgee-platform/compare/v3.2.0...v3.2.1) (2023-01-16)


### Bug Fixes

* API Docs > document languages parameter in getAllTranslations ([#1505](https://github.com/tolgee/tolgee-platform/issues/1505)) ([881245e](https://github.com/tolgee/tolgee-platform/commit/881245ea975e19aab83d75a9a5cfde392dea3987))

# [3.2.0](https://github.com/tolgee/tolgee-platform/compare/v3.1.1...v3.2.0) (2023-01-13)


### Features

* Import improvements ([#1500](https://github.com/tolgee/tolgee-platform/issues/1500)) ([9446602](https://github.com/tolgee/tolgee-platform/commit/9446602cf811ae6a8589e9f2f258f1afcc4b27fe))

## [3.1.1](https://github.com/tolgee/tolgee-platform/compare/v3.1.0...v3.1.1) (2023-01-12)


### Bug Fixes

* allow signup with invitation ([#1497](https://github.com/tolgee/tolgee-platform/issues/1497)) ([aa03960](https://github.com/tolgee/tolgee-platform/commit/aa039605a353680cfe16a38a2a4ee93fb1a9d12b))

# [3.1.0](https://github.com/tolgee/tolgee-platform/compare/v3.0.0...v3.1.0) (2023-01-12)


### Features

* searchable tags ([#1485](https://github.com/tolgee/tolgee-platform/issues/1485)) ([0c39250](https://github.com/tolgee/tolgee-platform/commit/0c392503f91211a9421a64065284afbf70a828e2))

# [3.0.0](https://github.com/tolgee/tolgee-platform/compare/v2.51.1...v3.0.0) (2023-01-11)


### Features

* Namespace support, removed deprecated endpoints ([#1491](https://github.com/tolgee/tolgee-platform/issues/1491)) ([4c7af00](https://github.com/tolgee/tolgee-platform/commit/4c7af00041f256148642284b39bb521f89f2b34e))


### BREAKING CHANGES

* Removed deprecated endpoints, changed v2 export API

# [3.0.0-alpha.8](https://github.com/tolgee/tolgee-platform/compare/v3.0.0-alpha.7...v3.0.0-alpha.8) (2023-01-11)


### Bug Fixes

* KeyListener & Merged main > tolgee-3 ([96a1ffa](https://github.com/tolgee/tolgee-platform/commit/96a1ffa42ed8cb53de4b60905863cfa76584db5c))
* Removed KeyListeners by accident ([0c35224](https://github.com/tolgee/tolgee-platform/commit/0c3522441a82c50f6ef87d0574c04e0169f719d8))
* Startup import sorted & refactored ([#1480](https://github.com/tolgee/tolgee-platform/issues/1480)) ([ba2c9f9](https://github.com/tolgee/tolgee-platform/commit/ba2c9f91e6802ab797db379c6369c9904af63559))


### Features

* add capterra tracker to signup page ([#1487](https://github.com/tolgee/tolgee-platform/issues/1487)) ([edca848](https://github.com/tolgee/tolgee-platform/commit/edca8488a5a5e454df0391410baabf9e8373b9a6))

# [3.0.0-alpha.7](https://github.com/tolgee/tolgee-platform/compare/v3.0.0-alpha.6...v3.0.0-alpha.7) (2023-01-10)


### Bug Fixes

* add fallback language ([#1458](https://github.com/tolgee/tolgee-platform/issues/1458)) ([3e3c031](https://github.com/tolgee/tolgee-platform/commit/3e3c03127f6ac471cf6baf691251a81fb15345c6))
* Default structure delimiter in translations endpoint ([#1468](https://github.com/tolgee/tolgee-platform/issues/1468)) ([83f0583](https://github.com/tolgee/tolgee-platform/commit/83f0583700536999408481265b4524a46113f72a))
* editor tooltips fix ([3486653](https://github.com/tolgee/tolgee-platform/commit/3486653d0bc7c458a518f89887fa6e769bdbdf42))
* error when adding comment to empty translation ([#1457](https://github.com/tolgee/tolgee-platform/issues/1457)) ([826ff0d](https://github.com/tolgee/tolgee-platform/commit/826ff0da7f85599c9136afc57864d657ea299768))
* fixes after merge ([31f44e8](https://github.com/tolgee/tolgee-platform/commit/31f44e8b72dba34ca5fdcbeda21fc5260c0213ef))
* fixes after merge ([b57e059](https://github.com/tolgee/tolgee-platform/commit/b57e059ced501bb877b3eb53e3fa39c6d51563fe))
* Many languages make the list row too high ([cc1a514](https://github.com/tolgee/tolgee-platform/commit/cc1a5143fb4566323ed325aa5264703f535f2798))
* switch to tolgee-js-5 ([7b6ef1d](https://github.com/tolgee/tolgee-platform/commit/7b6ef1dc69b6a4f19cdabded64edc44b66476b6c))
* update machine translations if base translation changes ([#1481](https://github.com/tolgee/tolgee-platform/issues/1481)) ([c0b87ae](https://github.com/tolgee/tolgee-platform/commit/c0b87aecccc1d2b74aa3eddc93328eb06e0d28df))


### Features

* add nested export selector ([6d03217](https://github.com/tolgee/tolgee-platform/commit/6d0321717e741c1335f1a19f56a730ed0601afb0))
* add nested export selector - e2e tests ([ed11498](https://github.com/tolgee/tolgee-platform/commit/ed11498a3bea721a581d300789df4a3d0c16afbc))
* add providers to signup screen ([#1326](https://github.com/tolgee/tolgee-platform/issues/1326)) ([fa5caac](https://github.com/tolgee/tolgee-platform/commit/fa5caac078d73609b7be110f30fcb4925a6c5121))
* Caching of translations endpoint & configurable structure delimiter ([#1464](https://github.com/tolgee/tolgee-platform/issues/1464)) ([eb23462](https://github.com/tolgee/tolgee-platform/commit/eb23462cf9df82126687c8a922d991aaecdb1b7d))
* store language on backend ([b4de63e](https://github.com/tolgee/tolgee-platform/commit/b4de63effb1868a95042a578f8e369141387f7dd))

### Bug Fixes

* Many languages make the list row too high ([cc1a514](https://github.com/tolgee/tolgee-platform/commit/cc1a5143fb4566323ed325aa5264703f535f2798))

# [3.0.0-alpha.6](https://github.com/tolgee/tolgee-platform/compare/v3.0.0-alpha.5...v3.0.0-alpha.6) (2023-01-05)


### Bug Fixes

* **import:** properly compute conflicts on upload ([#1486](https://github.com/tolgee/tolgee-platform/issues/1486)) ([775770e](https://github.com/tolgee/tolgee-platform/commit/775770eead278cf26254d7c901413c9a34eb488f))

# [3.0.0-alpha.5](https://github.com/tolgee/tolgee-platform/compare/v3.0.0-alpha.4...v3.0.0-alpha.5) (2023-01-03)


### Features

* add portuguese and improve static translations loading ([#1477](https://github.com/tolgee/tolgee-platform/issues/1477)) ([37b3574](https://github.com/tolgee/tolgee-platform/commit/37b35740534f9e8812dbd20bf289972841fdbbbe))

# [3.0.0-alpha.4](https://github.com/tolgee/tolgee-platform/compare/v3.0.0-alpha.3...v3.0.0-alpha.4) (2022-12-22)


### Bug Fixes

* Default structureDemiter & test in export ([#1469](https://github.com/tolgee/tolgee-platform/issues/1469)) ([3ced45f](https://github.com/tolgee/tolgee-platform/commit/3ced45fdd95ede8d7572bebbaed2c1cf2f039d8d))

# [3.0.0-alpha.3](https://github.com/tolgee/tolgee-platform/compare/v3.0.0-alpha.2...v3.0.0-alpha.3) (2022-12-21)


### Features

* update integration guides to v5 ([#1465](https://github.com/tolgee/tolgee-platform/issues/1465)) ([6786645](https://github.com/tolgee/tolgee-platform/commit/678664567c8ac6ef571a42f6389645c4866b95c7))

# [3.0.0-alpha.2](https://github.com/tolgee/tolgee-platform/compare/v3.0.0-alpha.1...v3.0.0-alpha.2) (2022-12-20)


### Features

* Caching of translations endpoint & configurable structure delimiter ([#1463](https://github.com/tolgee/tolgee-platform/issues/1463)) ([452bdbb](https://github.com/tolgee/tolgee-platform/commit/452bdbb79fc40eb98b185ea99a89097486bbaf80))

# [3.0.0-alpha.1](https://github.com/tolgee/tolgee-platform/compare/v2.46.0...v3.0.0-alpha.1) (2022-12-02)

# [2.50.0](https://github.com/tolgee/tolgee-platform/compare/v2.49.2...v2.50.0) (2023-01-04)


### Features

* add providers to signup screen ([#1326](https://github.com/tolgee/tolgee-platform/issues/1326)) ([fa5caac](https://github.com/tolgee/tolgee-platform/commit/fa5caac078d73609b7be110f30fcb4925a6c5121))

## [2.49.2](https://github.com/tolgee/tolgee-platform/compare/v2.49.1...v2.49.2) (2023-01-03)


### Bug Fixes

* update machine translations if base translation changes ([#1481](https://github.com/tolgee/tolgee-platform/issues/1481)) ([c0b87ae](https://github.com/tolgee/tolgee-platform/commit/c0b87aecccc1d2b74aa3eddc93328eb06e0d28df))

## [2.49.1](https://github.com/tolgee/tolgee-platform/compare/v2.49.0...v2.49.1) (2023-01-03)


### Bug Fixes

* Default structure delimiter in translations endpoint ([#1468](https://github.com/tolgee/tolgee-platform/issues/1468)) ([83f0583](https://github.com/tolgee/tolgee-platform/commit/83f0583700536999408481265b4524a46113f72a))

# [2.49.0](https://github.com/tolgee/tolgee-platform/compare/v2.48.0...v2.49.0) (2022-12-20)


### Features

* Caching of translations endpoint & configurable structure delimiter ([#1464](https://github.com/tolgee/tolgee-platform/issues/1464)) ([eb23462](https://github.com/tolgee/tolgee-platform/commit/eb23462cf9df82126687c8a922d991aaecdb1b7d))

# [2.48.0](https://github.com/tolgee/tolgee-platform/compare/v2.47.2...v2.48.0) (2022-12-19)


### Features

* add nested export selector ([6d03217](https://github.com/tolgee/tolgee-platform/commit/6d0321717e741c1335f1a19f56a730ed0601afb0))
* add nested export selector - e2e tests ([ed11498](https://github.com/tolgee/tolgee-platform/commit/ed11498a3bea721a581d300789df4a3d0c16afbc))

## [2.47.2](https://github.com/tolgee/tolgee-platform/compare/v2.47.1...v2.47.2) (2022-12-18)


### Bug Fixes

* add fallback language ([#1458](https://github.com/tolgee/tolgee-platform/issues/1458)) ([3e3c031](https://github.com/tolgee/tolgee-platform/commit/3e3c03127f6ac471cf6baf691251a81fb15345c6))

## [2.47.1](https://github.com/tolgee/tolgee-platform/compare/v2.47.0...v2.47.1) (2022-12-16)


### Bug Fixes

* error when adding comment to empty translation ([#1457](https://github.com/tolgee/tolgee-platform/issues/1457)) ([826ff0d](https://github.com/tolgee/tolgee-platform/commit/826ff0da7f85599c9136afc57864d657ea299768))

# [2.47.0](https://github.com/tolgee/tolgee-platform/compare/v2.46.2...v2.47.0) (2022-12-09)


### Bug Fixes

* editor tooltips fix ([3486653](https://github.com/tolgee/tolgee-platform/commit/3486653d0bc7c458a518f89887fa6e769bdbdf42))


### Features

* store language on backend ([b4de63e](https://github.com/tolgee/tolgee-platform/commit/b4de63effb1868a95042a578f8e369141387f7dd))

## [2.46.2](https://github.com/tolgee/tolgee-platform/compare/v2.46.1...v2.46.2) (2022-12-08)


### Bug Fixes

* switch to tolgee-js-5 ([7b6ef1d](https://github.com/tolgee/tolgee-platform/commit/7b6ef1dc69b6a4f19cdabded64edc44b66476b6c))

## [2.46.1](https://github.com/tolgee/tolgee-platform/compare/v2.46.0...v2.46.1) (2022-12-08)


### Features

* Namespaces support, removed deprecated v1 endpoints ([#1448](https://github.com/tolgee/tolgee-platform/issues/1448)) ([90b2f88](https://github.com/tolgee/tolgee-platform/commit/90b2f88f1be743c1e36f997c8ef79cd1d096c67e))


### BREAKING CHANGES

* Removed deprecated API endpoints

# [2.46.0](https://github.com/tolgee/tolgee-platform/compare/v2.45.11...v2.46.0) (2022-11-25)


### Features

* get current PAT info endpoint ([#1441](https://github.com/tolgee/tolgee-platform/issues/1441)) ([6c002c5](https://github.com/tolgee/tolgee-platform/commit/6c002c538315880694aa99794109b920499cfdb2))

## [2.45.11](https://github.com/tolgee/tolgee-platform/compare/v2.45.10...v2.45.11) (2022-11-14)


### Bug Fixes

* Invitation list twice in the Members view ([d412abd](https://github.com/tolgee/tolgee-platform/commit/d412abdd0199a13d27a4d4b12db10b25884807ec))

## [2.45.10](https://github.com/tolgee/tolgee-platform/compare/v2.45.9...v2.45.10) (2022-11-04)


### Bug Fixes

* Orphan removal of Translations & Comments, Retry intermittent E2… ([#1414](https://github.com/tolgee/tolgee-platform/issues/1414)) ([71a1830](https://github.com/tolgee/tolgee-platform/commit/71a183042162eb4d4e8bd886c314010bb2d0f6e5))

## [2.45.9](https://github.com/tolgee/tolgee-platform/compare/v2.45.8...v2.45.9) (2022-11-03)


### Bug Fixes

* Access project stats with API key - Closes [#1134](https://github.com/tolgee/tolgee-platform/issues/1134) ([#1206](https://github.com/tolgee/tolgee-platform/issues/1206)) ([526cf0c](https://github.com/tolgee/tolgee-platform/commit/526cf0c190d74a0c7b4dc82aa0c7aeda261dfccb))

## [2.45.8](https://github.com/tolgee/tolgee-platform/compare/v2.45.7...v2.45.8) (2022-10-26)


### Bug Fixes

* Healthcheck endpoint checking DB connection ([#1408](https://github.com/tolgee/tolgee-platform/issues/1408)) ([546a05a](https://github.com/tolgee/tolgee-platform/commit/546a05a49765b026263a0ecb897fe8c635f41af6))

## [2.45.7](https://github.com/tolgee/tolgee-platform/compare/v2.45.6...v2.45.7) (2022-10-18)


### Bug Fixes

* previous fix breaking refetching ([#1398](https://github.com/tolgee/tolgee-platform/issues/1398)) ([12de044](https://github.com/tolgee/tolgee-platform/commit/12de044f37a90afe905e90852ded962e8315c19c))

## [2.45.6](https://github.com/tolgee/tolgee-platform/compare/v2.45.5...v2.45.6) (2022-10-14)


### Bug Fixes

* Fix translation tools hiding ([4e184a0](https://github.com/tolgee/tolgee-platform/commit/4e184a03f4fb20a50ce0982ef45fe14df04d6965))

## [2.45.5](https://github.com/tolgee/tolgee-platform/compare/v2.45.4...v2.45.5) (2022-10-13)


### Bug Fixes

* Personal access token doesn't work when has no expiration ([#1394](https://github.com/tolgee/tolgee-platform/issues/1394)) ([974a3aa](https://github.com/tolgee/tolgee-platform/commit/974a3aa70b170def1973a42436f460c97f054d04))

## [2.45.4](https://github.com/tolgee/tolgee-platform/compare/v2.45.3...v2.45.4) (2022-10-07)


### Bug Fixes

* Delete user account in administration & search persistent while … ([#1392](https://github.com/tolgee/tolgee-platform/issues/1392)) ([216370c](https://github.com/tolgee/tolgee-platform/commit/216370cdac13c74bbd2f3a0e3b527b02097171dd))

## [2.45.3](https://github.com/tolgee/tolgee-platform/compare/v2.45.2...v2.45.3) (2022-10-07)


### Bug Fixes

* Catch invalid API key properly ([#1390](https://github.com/tolgee/tolgee-platform/issues/1390)) ([9ba8b9c](https://github.com/tolgee/tolgee-platform/commit/9ba8b9c99c14fa9227e5092781e37ddbf21ccb8d))

## [2.45.2](https://github.com/tolgee/tolgee-platform/compare/v2.45.1...v2.45.2) (2022-10-04)


### Bug Fixes

* supress not enough credit message ([#1387](https://github.com/tolgee/tolgee-platform/issues/1387)) ([b91a21a](https://github.com/tolgee/tolgee-platform/commit/b91a21aa15dbfafaaa304f1d471b15c8184c4319))

## [2.45.1](https://github.com/tolgee/tolgee-platform/compare/v2.45.0...v2.45.1) (2022-09-30)


### Bug Fixes

* Locking ([#1386](https://github.com/tolgee/tolgee-platform/issues/1386)) ([665375d](https://github.com/tolgee/tolgee-platform/commit/665375d279115d83f7ebc140ef5a0fe733a0250c))

# [2.45.0](https://github.com/tolgee/tolgee-platform/compare/v2.44.1...v2.45.0) (2022-09-30)


### Features

* Delete user account, fix no organization, fix organization bug ([#1377](https://github.com/tolgee/tolgee-platform/issues/1377)) ([cec33f1](https://github.com/tolgee/tolgee-platform/commit/cec33f146a3dbe4930ff8d658e764321210724d0))

## [2.44.1](https://github.com/tolgee/tolgee-platform/compare/v2.44.0...v2.44.1) (2022-09-29)


### Bug Fixes

* consistent sorting when sort is unspecified ([#1383](https://github.com/tolgee/tolgee-platform/issues/1383)) ([afd2a1d](https://github.com/tolgee/tolgee-platform/commit/afd2a1db034e1cae2bbaa4322691d5297e5747fc)), closes [#1345](https://github.com/tolgee/tolgee-platform/issues/1345)

# [2.44.0](https://github.com/tolgee/tolgee-platform/compare/v2.43.2...v2.44.0) (2022-09-15)


### Features

* limit number of selected languages ([f0d081c](https://github.com/tolgee/tolgee-platform/commit/f0d081c8007a1a08c17d1f7f223509b41fa9d238))

## [2.43.2](https://github.com/tolgee/tolgee-platform/compare/v2.43.1...v2.43.2) (2022-09-14)


### Bug Fixes

* Fix right-to-left in MT suggestions, history and activity ([#1372](https://github.com/tolgee/tolgee-platform/issues/1372)) ([6e38d77](https://github.com/tolgee/tolgee-platform/commit/6e38d775371358bb948b4b2ecce0fe972e7a4de1))

## [2.43.1](https://github.com/tolgee/tolgee-platform/compare/v2.43.0...v2.43.1) (2022-09-13)


### Bug Fixes

* Fix MFA tests ([#1371](https://github.com/tolgee/tolgee-platform/issues/1371)) ([fdf06b4](https://github.com/tolgee/tolgee-platform/commit/fdf06b4b363c8689be552dc4b27bc7ae9f295b89))

# [2.43.0](https://github.com/tolgee/tolgee-platform/compare/v2.42.1...v2.43.0) (2022-09-12)


### Features

* account security enhancements ([#1365](https://github.com/tolgee/tolgee-platform/issues/1365)) ([8cc4fc2](https://github.com/tolgee/tolgee-platform/commit/8cc4fc228c8ab3c4f6378d62042e0f288b728692))

## [2.42.1](https://github.com/tolgee/tolgee-platform/compare/v2.42.0...v2.42.1) (2022-09-12)


### Bug Fixes

* Translations view optimization ([57f28a2](https://github.com/tolgee/tolgee-platform/commit/57f28a2a4ec4fedcee87b6fd89e0ceb981583a0b))

# [2.42.0](https://github.com/tolgee/tolgee-platform/compare/v2.41.0...v2.42.0) (2022-09-12)


### Features

* Fetch languages with delay ([faecca3](https://github.com/tolgee/tolgee-platform/commit/faecca380b27f21091661d4e2de20c6522311eaa))

# [2.41.0](https://github.com/tolgee/tolgee-platform/compare/v2.40.0...v2.41.0) (2022-09-11)


### Features

* Filter by multiple key names, fixed lazy loading ([f62a2f2](https://github.com/tolgee/tolgee-platform/commit/f62a2f2d4b726d0a766bb7e93bcd55c8b6f40a5e))

# [2.40.0](https://github.com/tolgee/tolgee-platform/compare/v2.39.2...v2.40.0) (2022-09-09)


### Features

* Support for right-to-left languages ([4174b96](https://github.com/tolgee/tolgee-platform/commit/4174b962d1d4e490bc84e26cd7f36f8998af8783))

## [2.39.2](https://github.com/tolgee/tolgee-platform/compare/v2.39.1...v2.39.2) (2022-09-09)


### Bug Fixes

* Faster startup ([bae9076](https://github.com/tolgee/tolgee-platform/commit/bae9076cbf6ded2223db545409aa61d497a3de4b))

## [2.39.1](https://github.com/tolgee/tolgee-platform/compare/v2.39.0...v2.39.1) (2022-09-09)


### Bug Fixes

* Websocket client data nullability ([6c8bb06](https://github.com/tolgee/tolgee-platform/commit/6c8bb064d0bbd7aa28269642210d78a691c1e38b))

# [2.39.0](https://github.com/tolgee/tolgee-platform/compare/v2.38.1...v2.39.0) (2022-09-06)


### Features

* Websockets improvements & listening on frontend ([7a66450](https://github.com/tolgee/tolgee-platform/commit/7a66450ddfb38ecc157881d89cd3987e1a204adf))

## [2.38.1](https://github.com/tolgee/tolgee-platform/compare/v2.38.0...v2.38.1) (2022-09-01)


### Bug Fixes

* update tolgee-js ([a9432ca](https://github.com/tolgee/tolgee-platform/commit/a9432caf53f8cc046d2c9f649b34a89a753d28ec))

# [2.38.0](https://github.com/tolgee/tolgee-platform/compare/v2.37.1...v2.38.0) (2022-08-29)


### Features

* Personal Access Tokens & API key improvements ([3312746](https://github.com/tolgee/tolgee-platform/commit/3312746f5d2bcaf1ef0f73fcafaff54677a62d41))

## [2.37.1](https://github.com/tolgee/tolgee-platform/compare/v2.37.0...v2.37.1) (2022-08-24)


### Bug Fixes

* Update dependencies ([8555515](https://github.com/tolgee/tolgee-platform/commit/85555150a3b7a3b9830be231d0f3afcab1e11e86))

# [2.37.0](https://github.com/tolgee/tolgee-platform/compare/v2.36.1...v2.37.0) (2022-08-19)


### Features

* Auto translation endpoint ([114b865](https://github.com/tolgee/tolgee-platform/commit/114b865b5f86942f262cc8b622896b5e70519021))

## [2.36.1](https://github.com/tolgee/tolgee-platform/compare/v2.36.0...v2.36.1) (2022-08-16)


### Bug Fixes

* don't crash when invalid flag ([14ed09b](https://github.com/tolgee/tolgee-platform/commit/14ed09b7792f3e0e7e55270cd7f6f501bb0e772b))

# [2.36.0](https://github.com/tolgee/tolgee-platform/compare/v2.35.1...v2.36.0) (2022-08-13)


### Features

* Azure Cognitive Translation ([c5daa08](https://github.com/tolgee/tolgee-platform/commit/c5daa080ab7bc994f5af3970f04f83f82a120843))
* Better screenshot quality, thumbnails generated, timestamp validation improved ([2b950c9](https://github.com/tolgee/tolgee-platform/commit/2b950c9530b7f050c450bbc6532e997df886542e))
* Language endpoints accessible via API ([2bc365d](https://github.com/tolgee/tolgee-platform/commit/2bc365d4982bd7f17e1bc61d9f434555cd1899b9))

## [2.35.1](https://github.com/tolgee/tolgee-platform/compare/v2.35.0...v2.35.1) (2022-08-12)


### Bug Fixes

* Languages store in localstorage only when changed ([a05efcf](https://github.com/tolgee/tolgee-platform/commit/a05efcfdf3490f0629e71e8a9413e9f492edf77a))

# [2.35.0](https://github.com/tolgee/tolgee-platform/compare/v2.34.0...v2.35.0) (2022-08-12)


### Bug Fixes

* API keys dialog & Creating API key as Admin ([8714e5d](https://github.com/tolgee/tolgee-platform/commit/8714e5d31625ab7a2da2644e54030617ef6fc45a))


### Features

* Better screenshot quality, thumbnails generated, timestamp validation improved ([8ad61ca](https://github.com/tolgee/tolgee-platform/commit/8ad61ca32b304080bacf6c0c450776d8048ca66d))

# [2.34.0](https://github.com/tolgee/tolgee-platform/compare/v2.33.0...v2.34.0) (2022-08-10)


### Features

* add organization billing redirect ([d0fa13f](https://github.com/tolgee/tolgee-platform/commit/d0fa13fa36f45064d6894e33036b461ad1a01fdc))

# [2.33.0](https://github.com/tolgee/tolgee-platform/compare/v2.32.6...v2.33.0) (2022-08-10)


### Bug Fixes

* All organization migration length ([bc72760](https://github.com/tolgee/tolgee-platform/commit/bc72760d7c3a01169522482a38741b598c6ddc0a))
* Billing - credits consuming ([dde024c](https://github.com/tolgee/tolgee-platform/commit/dde024cb436ada79a76fa6093f3cdb00c26e4748))
* Billing - fix db isolation, fix checkout process ([7c6b95c](https://github.com/tolgee/tolgee-platform/commit/7c6b95ce6e1397d2c20a7b2f8ca7a13746e0a29b))
* Billing - fix lazy module loading ([09d2a3e](https://github.com/tolgee/tolgee-platform/commit/09d2a3e7d69b3d0d46047f7368e8dbac4650683a))
* Billing - fix schemas, refactor, clean db ([df1ab52](https://github.com/tolgee/tolgee-platform/commit/df1ab5281b53901c993b05f18def05d223732573))
* Billing - handling credits, WIP check on key/language adding ([51f8013](https://github.com/tolgee/tolgee-platform/commit/51f80131491e11531d3ed6c9a651d61899c0b9f3))
* Billing - missing schema, rebasing issue ([b33ef1d](https://github.com/tolgee/tolgee-platform/commit/b33ef1d692084c7fc1eb695af89a68cb8c8ca12f))
* Billing - pipeline & index on free subscription ([48b0123](https://github.com/tolgee/tolgee-platform/commit/48b0123cf8d63e5e24fe15c0e7b4c750442d1268))
* Billing - webhooks, refactoring, endpoints, frontend ([00bbcb1](https://github.com/tolgee/tolgee-platform/commit/00bbcb11cbe76902a339a0924153fdc34da7af78))
* Credit consumption when freeCreditAmount = -1 ([b93fe64](https://github.com/tolgee/tolgee-platform/commit/b93fe641192ef826aba8adec6b47b77c249601e1))
* Don't create organization when accepting organization ([672644e](https://github.com/tolgee/tolgee-platform/commit/672644e378726b876ab017e3b8175597b6b963bc))
* Fix billing plan background color ([acb2889](https://github.com/tolgee/tolgee-platform/commit/acb2889ba718820aa9dc719cb259030552ade31e))
* Fix Mt Credit bucket uniqueness. Restore user accounts in bucket and project ([cea81ca](https://github.com/tolgee/tolgee-platform/commit/cea81cac148f9c61b0bcd8865cc096f7a2643f8c))
* Fixes ([0300d96](https://github.com/tolgee/tolgee-platform/commit/0300d968a28a297b4b9427637fc81ce72a4a2a5c))
* Infinite loop on startup in no-auth mode ([2f87dcb](https://github.com/tolgee/tolgee-platform/commit/2f87dcb625a08856c2d71d2fec77d42f270e5f16))
* Init bucket size ([8045a09](https://github.com/tolgee/tolgee-platform/commit/8045a09811cc2318b4979d519c0f9838bf93ae22))
* Initial project stats ([eb17369](https://github.com/tolgee/tolgee-platform/commit/eb173697b7bd0d13066900350db3fa57e86dd0a8))
* Initial project stats ([ce341c9](https://github.com/tolgee/tolgee-platform/commit/ce341c96ae851f71a3518f503af36f9fc15fb89b))
* Languages order in project dashboard ([18a3a49](https://github.com/tolgee/tolgee-platform/commit/18a3a49114a06ce156652308ba0d68bef14d222f))
* Minor fixes, applied credit invoices fixed, added subscription period ([7b301c7](https://github.com/tolgee/tolgee-platform/commit/7b301c76598697d097f3fe7774e1b33cf6f2821a))
* More decimals in invoices ([a3fea1f](https://github.com/tolgee/tolgee-platform/commit/a3fea1fba4864b37152107422bf01c9788824e7a))
* Mt credit bucket creation retry ([a20b9a2](https://github.com/tolgee/tolgee-platform/commit/a20b9a2867335302e5ce0cbcff05f363cbdc69f0))
* Only one email in billing data, added language to initial data, usage contains refill date of MT bucket ([0e76259](https://github.com/tolgee/tolgee-platform/commit/0e7625943de7b0bc64533f44ddf9d97cce35d74c))
* Preferred organization is handled by frontend ([8b80912](https://github.com/tolgee/tolgee-platform/commit/8b8091294b3a0498f7af8da3a1106f37ae5bf6ce))
* Preferred organization reset on remove from organization / organization project ([cdb7e59](https://github.com/tolgee/tolgee-platform/commit/cdb7e59cca327c8e96f63093abc59c198e0d32df))
* Project stats optimization ([cbe21af](https://github.com/tolgee/tolgee-platform/commit/cbe21af205cffa7e1753fb0b7924a1c14148cdfd))
* Remove email recipient form ([b407987](https://github.com/tolgee/tolgee-platform/commit/b4079873e7751883fee4d5c6a147d57ae97b3e87))
* stop admin frame from flickering on loading ([12a3140](https://github.com/tolgee/tolgee-platform/commit/12a3140026593f0596670e36fcf056bed80be014))
* Testing ([5b04676](https://github.com/tolgee/tolgee-platform/commit/5b04676c7091f1e112d10357113bbe0b849463a6))
* Tests ([b3ea2e8](https://github.com/tolgee/tolgee-platform/commit/b3ea2e87039d892ccc232c96a1db7420d50e485d))
* Tests ([e09ece4](https://github.com/tolgee/tolgee-platform/commit/e09ece4d131470eb3464f4d3880aa906c6963d58))
* Tests ([24755ea](https://github.com/tolgee/tolgee-platform/commit/24755ea6d53a857a9674d08ff8c8d7705c9f5549))
* Tests ([5dd8730](https://github.com/tolgee/tolgee-platform/commit/5dd8730ea22738b941ea33a0d4f753f6a765b45e))
* Tests ([74a7ddb](https://github.com/tolgee/tolgee-platform/commit/74a7ddbace177b7601caa35375de6ddf24e0f5f6))
* Tests -> fix delete language ([272dcbe](https://github.com/tolgee/tolgee-platform/commit/272dcbe27798ae6fa9fabf7b607af1ac19d17cb7))
* WIP: Credits, consumption, invoicing ([d524e5d](https://github.com/tolgee/tolgee-platform/commit/d524e5d672f0453fc095728baf40ae858761abac))
* WIP: Not adding credits twice when webhook fails, yearly subscription ([fc8e0c2](https://github.com/tolgee/tolgee-platform/commit/fc8e0c26f5cf52762d143a1d82065702c6cda25c))
* WIP: Not adding credits twice when webhook fails, yearly subscription ([0eff163](https://github.com/tolgee/tolgee-platform/commit/0eff163c1bdce652a317113f389e087de99809e4))


### Features

* active plan period end and plan upgrades ([9057133](https://github.com/tolgee/tolgee-platform/commit/9057133069f159ede21b5109d37355e39b420250))
* Add current organization and organization switch ([53cd803](https://github.com/tolgee/tolgee-platform/commit/53cd8037df2929a9c6a832a42a0d2e1d6b066f98))
* Add current organization and organization switch - add billing limit warning ([a9cdd44](https://github.com/tolgee/tolgee-platform/commit/a9cdd442ecd1c25776346c2056b8944b1ca5d959))
* Add current organization and organization switch - add danger zone to organization ([251ddee](https://github.com/tolgee/tolgee-platform/commit/251ddee3976fdd5dd60047a1cc19d6f28f4e0019))
* Add current organization and organization switch - fix tests ([48fba6d](https://github.com/tolgee/tolgee-platform/commit/48fba6d15aa27cb45d401e551c28a656263742f6))
* Add current organization and organization switch - fix tests + backend ([a851de7](https://github.com/tolgee/tolgee-platform/commit/a851de71eb8c9542f655d342004a7b057f9137f7))
* Add current organization and organization switch - handle preferred org change ([407e391](https://github.com/tolgee/tolgee-platform/commit/407e391d19502cde497652c5437a5a9023861281))
* Add current organization and organization switch - improve navigation on mobile ([74281ef](https://github.com/tolgee/tolgee-platform/commit/74281ef789fd85799a2fc38229302be71a8b15ee))
* Add current organization and organization switch - improve security logic ([7f5b8b1](https://github.com/tolgee/tolgee-platform/commit/7f5b8b16e8faf0603722117c5e24438aab1e8472))
* Add current organization and organization switch - organization always present ([b10ddf6](https://github.com/tolgee/tolgee-platform/commit/b10ddf6b52bea1341d9d13a077139ea298d32af7))
* Add current organization and organization switch - organization switch testing ([37529af](https://github.com/tolgee/tolgee-platform/commit/37529af9033da24fcec35068033d972d7dced411))
* Add current organization and organization switch - refactor ([198256f](https://github.com/tolgee/tolgee-platform/commit/198256faa4fbc31bc1010d56fe2853f513113ac9))
* Add initial data endpoint and create organization when no preferred to return ([d3d218f](https://github.com/tolgee/tolgee-platform/commit/d3d218f54ec4841523e98f49aa852afe6d03f99e))
* Add projects with stats endpoint to organization scope ([7e0ba39](https://github.com/tolgee/tolgee-platform/commit/7e0ba394fc26a02516f4a68b9ccfa37ef8bad12a))
* Administration > Backend testing ([705617d](https://github.com/tolgee/tolgee-platform/commit/705617df0d189860d795c4b962d5cf6c0b6f723f))
* Administration > E2E ([642a5f2](https://github.com/tolgee/tolgee-platform/commit/642a5f244e772e89cd4f8aefc5f33160331a1462))
* Administration > E2E ([4d11a68](https://github.com/tolgee/tolgee-platform/commit/4d11a6872e35fa3f2121b9371b669eb9e9e622b5))
* Administration > Test userCanCreateOrganization property ([e51140d](https://github.com/tolgee/tolgee-platform/commit/e51140d39dc79c7da6f7b8e5f3c7fc0d903d9f0e))
* All organization migration ([f05a49f](https://github.com/tolgee/tolgee-platform/commit/f05a49f43e5a30cf7c0e71fcdcb3dea6f727aea3))
* Allways organization logic ([bc99b3c](https://github.com/tolgee/tolgee-platform/commit/bc99b3cd2be024ddc64cd170ee176cca0d02f1ac))
* Allways organization logic > fix tests ([e0ae2e8](https://github.com/tolgee/tolgee-platform/commit/e0ae2e864395acae3ebee878834372d1c28f0a46))
* Always organization logic > fix tests ([5c8e1c3](https://github.com/tolgee/tolgee-platform/commit/5c8e1c3392915c564554f21510f73d7c79b31570))
* Always organization logic > fix tests ([eb8c1d4](https://github.com/tolgee/tolgee-platform/commit/eb8c1d4b01ace6b76387708964608696cf0d52fe))
* Always organization logic > minor fixes ([82f3bd5](https://github.com/tolgee/tolgee-platform/commit/82f3bd57efe0cc41aa2865e8fc76cfeaf429ce27))
* Auto switch to the organization after acceptiong invitation ([cadbb94](https://github.com/tolgee/tolgee-platform/commit/cadbb94c8c053f930c37c0617faaa5d68511bb09))
* Billing - Cache Language & Key count, fix liquibase ([e2694f4](https://github.com/tolgee/tolgee-platform/commit/e2694f4368c5f6b8532948aeced70e23747c0aaf))
* Billing - error when plan exceeded ([60f8d9a](https://github.com/tolgee/tolgee-platform/commit/60f8d9a34c59d55b9e181c9dfb780c2ff0ec3d4a))
* Billing -> Early adopter plan ([f7ad64a](https://github.com/tolgee/tolgee-platform/commit/f7ad64a671e1e9ee38486a5984da76f3bb133055))
* Billing & OpenApi improvements ([d00c980](https://github.com/tolgee/tolgee-platform/commit/d00c9805db48d413a4263092f850427425d81aca))
* Billing > Add included mt credits to the usage response ([1922176](https://github.com/tolgee/tolgee-platform/commit/1922176eb78afe7ab07e2535f5b3340f3a89e75a))
* Billing > fix usage endpoint accessibility, add billing public config ([ca85eb3](https://github.com/tolgee/tolgee-platform/commit/ca85eb35a5a3e0445e821bed2ad4773720dc0962))
* Billing > Tested Controllers ([05d3692](https://github.com/tolgee/tolgee-platform/commit/05d3692c7c1e0e52704779cc3ec4ea4c803ee7df))
* Billing > Update preparation with invoice items ([670be8c](https://github.com/tolgee/tolgee-platform/commit/670be8c794e088c80d877d7dfe006bd5e099de48))
* Billing > WIP: Testing Webhook ([9ab0592](https://github.com/tolgee/tolgee-platform/commit/9ab059234c16ee8f9d33f63817d3d0d631476017))
* Billing FE ([bd3c245](https://github.com/tolgee/tolgee-platform/commit/bd3c2458574967786eee283b028da5d187f54400))
* Billing FE - active plan info separated ([8a58cd8](https://github.com/tolgee/tolgee-platform/commit/8a58cd8297888d70111db27264f9329f602a31c9))
* Billing FE - fix e2e tests ([57a36a7](https://github.com/tolgee/tolgee-platform/commit/57a36a71795e426ea33d45b2c9daa330e453bfde))
* Billing FE - hide billing when not enabled ([042cbcb](https://github.com/tolgee/tolgee-platform/commit/042cbcb55e05c4f63a10e8b391cb91e597f809b8))
* Billing FE - stats on dashboard ([c665206](https://github.com/tolgee/tolgee-platform/commit/c665206c6ccce23198338cc3129354557242c058))
* **Billing:** Plans displayed same way as on website ([f22be77](https://github.com/tolgee/tolgee-platform/commit/f22be77af0b7a57b34a8bf8b270f1ef43bd91f62))
* Credit refill date visible ([a680f84](https://github.com/tolgee/tolgee-platform/commit/a680f84d2994672115c196b41572e8e7e1536ec0))
* Custom plans ([fec2426](https://github.com/tolgee/tolgee-platform/commit/fec2426044d3480f19e4954864cd6d4eb00d38e6))
* Early adopter plans & availability ([f39af5f](https://github.com/tolgee/tolgee-platform/commit/f39af5f4477c6b850f4ed49458b30edb9b058003))
* Fix tests ([6e856d7](https://github.com/tolgee/tolgee-platform/commit/6e856d70f91bba6adf0ca68dad9f1c75baf20906))
* Improve usage fetching logic ([ed7f68d](https://github.com/tolgee/tolgee-platform/commit/ed7f68da2977f7e468426ed930b33b7e73a2cb90))
* Improve usage fetching logic - add to user menu ([c4989d4](https://github.com/tolgee/tolgee-platform/commit/c4989d4ce82bc0b08687d667ef081e71dddb13ee))
* Improve usage fetching logic - improve billing view ([79bb785](https://github.com/tolgee/tolgee-platform/commit/79bb785c7c5e4523234f7fe4dc18e0e8a3b82604))
* Improve usage fetching logic - update error messages ([289a422](https://github.com/tolgee/tolgee-platform/commit/289a4223cf15cc28d694a0dc8d01e91a6ae0e9bc))
* Invoice e-mails > send the invoice e-mail ([9d4b3e8](https://github.com/tolgee/tolgee-platform/commit/9d4b3e8d8b748fa80ca2e321d88f7775caf43989))
* Invoice e-mails > store e-mail address ([5b86dd5](https://github.com/tolgee/tolgee-platform/commit/5b86dd58a1624eed8af7cdbc6d97116df2ba3177))
* Invoice e-mails > test send mail ([ef3d3d3](https://github.com/tolgee/tolgee-platform/commit/ef3d3d3551cf73c401621dcea43ea041f079f5e4))
* Invoice e-mails > test send mail ([6453499](https://github.com/tolgee/tolgee-platform/commit/64534997a138e53a75a1bffbf77ac9fdd0f16535))
* Organizations searchable ([4bcb09d](https://github.com/tolgee/tolgee-platform/commit/4bcb09dc928dcbcc054cee058bf85a67dc9f0e40))
* Paywall - database isolation, tables, population ([203bd6f](https://github.com/tolgee/tolgee-platform/commit/203bd6f48a250ad2f030c010ee2073b78b8e7582))
* Paywall TG-405 ([25e5ad5](https://github.com/tolgee/tolgee-platform/commit/25e5ad5056e4f8a922e55a4c9660fc8ff922c2b1))
* Projects always owned by organization ([3000bdb](https://github.com/tolgee/tolgee-platform/commit/3000bdb480fa63c9da7e313630bbf3e504733672))
* Projects always owned by organization > fix it all ([06c48b4](https://github.com/tolgee/tolgee-platform/commit/06c48b475a6ae98f5130c46de0fc10cf5da7edf8))
* Projects always owned by organization > fix tsc ([6c22a74](https://github.com/tolgee/tolgee-platform/commit/6c22a7489cfc9143dd2b8de69d470b5004017ed0))
* Projects always owned by organization > testing ([c95ed67](https://github.com/tolgee/tolgee-platform/commit/c95ed679b5a13acace1c9d80c13c9e465910e08c))
* Search in organizations ([694370c](https://github.com/tolgee/tolgee-platform/commit/694370cbf634f54c3259f917b704ef480938ba02))
* Server administration ([d697221](https://github.com/tolgee/tolgee-platform/commit/d69722193e593283b60e5ea4604929c142d88e16))
* Server administration > Organizations admin ([88b7cb8](https://github.com/tolgee/tolgee-platform/commit/88b7cb8aabc26c08bdd24058637629edd7a18a73))
* Server administration > remove user can create project option ([2b9e255](https://github.com/tolgee/tolgee-platform/commit/2b9e25528f1e4e8e276d75ec9238d5a2751eaff2))
* Server administration > Users & debug customer account ([9a46b95](https://github.com/tolgee/tolgee-platform/commit/9a46b95d4907c21247a47a728c09f112b5adb5d7))
* show taxed amount when transferring to different plan ([2c11ec0](https://github.com/tolgee/tolgee-platform/commit/2c11ec01b527810a3196337024e2ccee9d21dc06))
* Testing ([d9c4a09](https://github.com/tolgee/tolgee-platform/commit/d9c4a099126f5a4b02ef9cd39eb71ef6ec5019d1))
* Update styles to match UX ([9969fab](https://github.com/tolgee/tolgee-platform/commit/9969fab4bffbe125026272d64925d32759694ae6))
* Webhook & Invoicing tests ([1b7bd29](https://github.com/tolgee/tolgee-platform/commit/1b7bd295d9df3bc3b844ff75d26c5eb6322a3286))
* Wip user preferences, organization select etc. ([cd44412](https://github.com/tolgee/tolgee-platform/commit/cd4441226e67efeded0ffcc168694e026e986b24))

## [2.32.6](https://github.com/tolgee/tolgee-platform/compare/v2.32.5...v2.32.6) (2022-08-10)


### Bug Fixes

* Editor end button ([30ac376](https://github.com/tolgee/tolgee-platform/commit/30ac3760848b834ea08f79afad7758c6f0e13785))

## [2.32.5](https://github.com/tolgee/tolgee-platform/compare/v2.32.4...v2.32.5) (2022-07-27)


### Bug Fixes

* Initial user should be admin, expose the user role ([39c38d3](https://github.com/tolgee/tolgee-platform/commit/39c38d3f86551ee09dcdf50d7ae44eabbb90a246))

## [2.32.4](https://github.com/tolgee/tolgee-platform/compare/v2.32.3...v2.32.4) (2022-07-12)


### Bug Fixes

* Stats on project list by word counts ([4516bc5](https://github.com/tolgee/tolgee-platform/commit/4516bc5dee17a5b0ab4cea0dae0e7a59de2ec4f4))

## [2.32.3](https://github.com/tolgee/tolgee-platform/compare/v2.32.2...v2.32.3) (2022-07-08)


### Bug Fixes

* OpenApi docs ([a907741](https://github.com/tolgee/tolgee-platform/commit/a9077416bb9df6d91e9cf212603fdb2bc737b42d))

## [2.32.2](https://github.com/tolgee/tolgee-platform/compare/v2.32.1...v2.32.2) (2022-07-06)


### Bug Fixes

* Return tags sorted by name ([d5a3052](https://github.com/tolgee/tolgee-platform/commit/d5a305228cdbe11e54f3ef0f04a4d14850b6b75d))

## [2.32.1](https://github.com/tolgee/tolgee-platform/compare/v2.32.0...v2.32.1) (2022-07-05)


### Bug Fixes

* OpenApi import documentation ([99d4d78](https://github.com/tolgee/tolgee-platform/commit/99d4d78bb6650defa6b818b26f4e019ecbe5931f))

# [2.32.0](https://github.com/tolgee/tolgee-platform/compare/v2.31.1...v2.32.0) (2022-06-27)


### Bug Fixes

* Lighter default text color ([0bc018e](https://github.com/tolgee/tolgee-platform/commit/0bc018eae61435049b66868a7ba78dcdf961d3b5))


### Features

* API key in Header and fixed export with API key ([746bd26](https://github.com/tolgee/tolgee-platform/commit/746bd2643fd4cc430473fd444bbc2ec989295af5))

## [2.31.1](https://github.com/tolgee/tolgee-platform/compare/v2.31.0...v2.31.1) (2022-06-15)


### Bug Fixes

* JS and CSS files caching ([47409de](https://github.com/tolgee/tolgee-platform/commit/47409de12b91b43b6f949c3ace8a8f43e404f693))
* Set content-type header and extend error logger ([5740126](https://github.com/tolgee/tolgee-platform/commit/5740126324864f4224a46985dac90cc96194b7a0))

# [2.31.0](https://github.com/tolgee/tolgee-platform/compare/v2.30.3...v2.31.0) (2022-06-10)


### Features

* Add chatwoot to tolgee ([bff4be2](https://github.com/tolgee/tolgee-platform/commit/bff4be2a6155043d668787aea8717374e73de13f))

## [2.30.3](https://github.com/tolgee/tolgee-platform/compare/v2.30.2...v2.30.3) (2022-06-09)


### Bug Fixes

* Avoid infinite loading on saving error ([c26d94c](https://github.com/tolgee/tolgee-platform/commit/c26d94c570cc8ac3c21576c5ad50ca0c6b2a432a))
* Editor long words not wrapping ([abb664e](https://github.com/tolgee/tolgee-platform/commit/abb664e73a7f2c68a10b0cd5b82a5295c8ac73cf))
* Use T component in messaging to avoid blank error messages ([d285c01](https://github.com/tolgee/tolgee-platform/commit/d285c0189ddca8754aa226f905812eccd242c2b3))

## [2.30.2](https://github.com/tolgee/tolgee-platform/compare/v2.30.1...v2.30.2) (2022-06-09)


### Bug Fixes

* Max key length to 2000 - Closes [#1184](https://github.com/tolgee/tolgee-platform/issues/1184) ([ab7d5a9](https://github.com/tolgee/tolgee-platform/commit/ab7d5a9e8805c3551eb1ed45f4c8c1636674324b))
* Using API key endpoints in no auth mode ([f4a1001](https://github.com/tolgee/tolgee-platform/commit/f4a10019bad06b2926517774e42eab4b2ebddf38))

## [2.30.1](https://github.com/tolgee/tolgee-platform/compare/v2.30.0...v2.30.1) (2022-06-08)


### Bug Fixes

* Group actions loading and better hiding logic ([422ae08](https://github.com/tolgee/tolgee-platform/commit/422ae0858efe9b179563d5396934396a9220ab0b))
* Group selection keep open only while mouse over ([68968f4](https://github.com/tolgee/tolgee-platform/commit/68968f42938517d6149a2a93fbc3f946c9ae9d0f))
* Minor fixes ([9c56baf](https://github.com/tolgee/tolgee-platform/commit/9c56baf7f4ce35a0f287923f3c6272fea22de3eb))
* Minor fixes - adapt FE ([0c66a1e](https://github.com/tolgee/tolgee-platform/commit/0c66a1ef231ba1624efc32adbf9526d8974cf266))
* V2 Export controller access with API key ([b1c83b6](https://github.com/tolgee/tolgee-platform/commit/b1c83b61b16affdaf9d89917e68b471b5c4fb551))

# [2.30.0](https://github.com/tolgee/tolgee-platform/compare/v2.29.2...v2.30.0) (2022-06-07)


### Bug Fixes

* Use new delete endpoint for keys delete ([20cac29](https://github.com/tolgee/tolgee-platform/commit/20cac297ce33307c71322473077e3631bae120b5))


### Features

* Delete multiple keys via DELETE endpoint with key ids in request body ([32c5131](https://github.com/tolgee/tolgee-platform/commit/32c51310e1e28961e8a3b5896f0921f42298407f))

## [2.29.2](https://github.com/tolgee/tolgee-platform/compare/v2.29.1...v2.29.2) (2022-06-07)


### Bug Fixes

* Activity title same in compact view and detail ([f6270ac](https://github.com/tolgee/tolgee-platform/commit/f6270ac6ba1a22a75f335d2439fc78c843153aab))
* Show partly selected as indeterminate ([96e552e](https://github.com/tolgee/tolgee-platform/commit/96e552e7b9af15279cdc8db9e60d2f7327d37661))

## [2.29.1](https://github.com/tolgee/tolgee-platform/compare/v2.29.0...v2.29.1) (2022-06-07)


### Bug Fixes

* Select all endpoint should return distinct key ids ([e7dc56e](https://github.com/tolgee/tolgee-platform/commit/e7dc56e1774acb8fff5095eb7981d05064185aa8))

# [2.29.0](https://github.com/tolgee/tolgee-platform/compare/v2.28.0...v2.29.0) (2022-06-06)


### Features

* Selection menu + select all ([2443f4b](https://github.com/tolgee/tolgee-platform/commit/2443f4b93109af52455424e9fe9655f410a449c1))

# [2.28.0](https://github.com/tolgee/tolgee-platform/compare/v2.27.3...v2.28.0) (2022-06-06)


### Features

* Implement OAuth2 login ([f91cfb4](https://github.com/tolgee/tolgee-platform/commit/f91cfb4866e9ec168b4e061401bc0f66ea09ebec))

## [2.27.3](https://github.com/tolgee/tolgee-platform/compare/v2.27.2...v2.27.3) (2022-05-31)


### Bug Fixes

* Better relase info in github - channel latest ([d33206a](https://github.com/tolgee/tolgee-platform/commit/d33206af9b0f5887262700a0a6b447c9ae49ad5e))

## [2.27.2](https://github.com/tolgee/tolgee-platform/compare/v2.27.1...v2.27.2) (2022-05-31)


### Bug Fixes

* Better relase info in github - channel latest ([d18a232](https://github.com/tolgee/tolgee-platform/commit/d18a23251a39de4e34eba28ef381e43779d8bbba))

## [2.27.1](https://github.com/tolgee/tolgee-platform/compare/v2.27.0...v2.27.1) (2022-05-31)


### Bug Fixes

* Better relase info in github - fix release-dry ([536d522](https://github.com/tolgee/tolgee-platform/commit/536d52239d455b18b857d98b53f7d3abed0ec98c))
* Better release info in github ([097556d](https://github.com/tolgee/tolgee-platform/commit/097556d4f30d0f22a6e99317a319c461519c735f))

# [2.27.0](https://github.com/tolgee/tolgee-platform/compare/v2.26.1...v2.27.0) (2022-05-27)


### Bug Fixes

* Alert proper icon ([6913765](https://github.com/tolgee/tolgee-platform/commit/6913765623b278f07e3013733d7ae8473b46f430))


### Features

* Avatar different accent for organization ([51401a6](https://github.com/tolgee/tolgee-platform/commit/51401a6792daf592eaa476f5ed7b2baa960fe47f))

## [2.26.1](https://github.com/tolgee/tolgee-platform/compare/v2.26.0...v2.26.1) (2022-05-23)


### Bug Fixes

* Dashboard loading placeholder and fix user avatar ([ac0d627](https://github.com/tolgee/tolgee-platform/commit/ac0d627f1b7822ad12358caa199e94ada4f7f363))

# [2.26.0](https://github.com/tolgee/tolgee-platform/compare/v2.25.1...v2.26.0) (2022-05-23)


### Features

* change window title order and update tolgee lib ([2ab63a5](https://github.com/tolgee/tolgee-platform/commit/2ab63a57a9398da2a9764b9c4787e11f82d887e0))

## [2.25.1](https://github.com/tolgee/tolgee-platform/compare/v2.25.0...v2.25.1) (2022-05-20)


### Bug Fixes

* Language permission doesn't work with user with multiple projects ([e6507d9](https://github.com/tolgee/tolgee-platform/commit/e6507d903cf8fead19ea110877824f2019f7a938))

# [2.25.0](https://github.com/tolgee/tolgee-platform/compare/v2.24.1...v2.25.0) (2022-05-20)


### Features

* multiplatform docker image ([c9a6f70](https://github.com/tolgee/tolgee-platform/commit/c9a6f708ec6fa18e6ea58a0f942d6b84933ab19a))

## [2.24.1](https://github.com/tolgee/tolgee-platform/compare/v2.24.0...v2.24.1) (2022-05-20)


### Bug Fixes

* the expected balance was not adapted to new credit consumption ([d742fe2](https://github.com/tolgee/tolgee-platform/commit/d742fe217f613083fa6c89a43b0643d3c8f524b5))

# [2.24.0](https://github.com/tolgee/tolgee-platform/compare/v2.23.2...v2.24.0) (2022-05-19)


### Bug Fixes

* E2E test ([68f5f83](https://github.com/tolgee/tolgee-platform/commit/68f5f83dd4541e59c6845e6bad20250932ba688c))
* Reformatting files correctly ([878d1ba](https://github.com/tolgee/tolgee-platform/commit/878d1ba82f6afdcce419b037a73e367207dfa6ad))


### Features

* Implement Google oauth login ([50ab9f2](https://github.com/tolgee/tolgee-platform/commit/50ab9f26d67ff2a012a1734bdc8f46dc9ca68ff6))

## [2.23.2](https://github.com/tolgee/tolgee-platform/compare/v2.23.1...v2.23.2) (2022-05-19)


### Bug Fixes

* App titles everywhere ([f9c4b5b](https://github.com/tolgee/tolgee-platform/commit/f9c4b5b4c8e80577fc2e94fcc49602166eff8b5b))

## [2.23.1](https://github.com/tolgee/tolgee-platform/compare/v2.23.0...v2.23.1) (2022-05-19)


### Bug Fixes

* Dashboard faster loading, members link and user name layout ([7f4710d](https://github.com/tolgee/tolgee-platform/commit/7f4710d6cd3e275edaf0c7cc047e2484b9e46e24))

# [2.23.0](https://github.com/tolgee/tolgee-platform/compare/v2.22.1...v2.23.0) (2022-05-19)


### Features

* Import accessible with API key ([14c0568](https://github.com/tolgee/tolgee-platform/commit/14c0568525b36d2abda95f6ab071ae48f06b4128))

## [2.22.1](https://github.com/tolgee/tolgee-platform/compare/v2.22.0...v2.22.1) (2022-05-18)


### Bug Fixes

* Invitation bugs ([033cd45](https://github.com/tolgee/tolgee-platform/commit/033cd45cfcadf2bd5cccef4d10d6d58636d694e4))

# [2.22.0](https://github.com/tolgee/tolgee-platform/compare/v2.21.0...v2.22.0) (2022-05-17)


### Features

* Add project avatar to navigation and fix long name overflows ([4a3e1f6](https://github.com/tolgee/tolgee-platform/commit/4a3e1f6b7259497333df5b89415cfe1ab26c8d7c))

# [2.21.0](https://github.com/tolgee/tolgee-platform/compare/v2.20.3...v2.21.0) (2022-05-17)


### Features

* **Dashboard:** languages clickable, history diffs ([06e9ef5](https://github.com/tolgee/tolgee-platform/commit/06e9ef5bd86617c8ca71bb7a2fe3bffe35058228))
* Project dashboard and activity backend, data migration ([d3d2ffa](https://github.com/tolgee/tolgee-platform/commit/d3d2ffaeef2fd22373835b4b6ebcc6f793575b76))
* Project dashboard and activity FE - remove styled inner classes ([7c057b2](https://github.com/tolgee/tolgee-platform/commit/7c057b210ebe0fe64237b22b521c43321728c3c2))

## [2.20.3](https://github.com/tolgee/tolgee-platform/compare/v2.20.2...v2.20.3) (2022-05-13)


### Bug Fixes

* Web integration guide ([d5ffbbf](https://github.com/tolgee/tolgee-platform/commit/d5ffbbf786566b322f54165d326fc602d6ddc686))

## [2.20.2](https://github.com/tolgee/tolgee-platform/compare/v2.20.1...v2.20.2) (2022-05-11)


### Bug Fixes

* E-mail is not provided to SendInBlue on GitHub signUp ([169faaf](https://github.com/tolgee/tolgee-platform/commit/169faaff27d62f96ca8d6cddb7d0784c1c8fd6c7))

## [2.20.1](https://github.com/tolgee/tolgee-platform/compare/v2.20.0...v2.20.1) (2022-05-11)


### Bug Fixes

* Dark mode - add contrast to emphasis colors ([40abeda](https://github.com/tolgee/tolgee-platform/commit/40abedafe0a73f6ac51ee7a4867186332ce45d4b))

# [2.20.0](https://github.com/tolgee/tolgee-platform/compare/v2.19.3...v2.20.0) (2022-05-11)


### Features

* Enable sentry performance measuring ([ec3db87](https://github.com/tolgee/tolgee-platform/commit/ec3db876a0c9abc904c977ab02b0d0c983e844ad))

## [2.19.3](https://github.com/tolgee/tolgee-platform/compare/v2.19.2...v2.19.3) (2022-05-09)


### Bug Fixes

* Fix minor bugs ([3137368](https://github.com/tolgee/tolgee-platform/commit/3137368f99dd89b63bf5371c79132662ac772360))

## [2.19.2](https://github.com/tolgee/tolgee-platform/compare/v2.19.1...v2.19.2) (2022-05-09)


### Bug Fixes

* Upgrade Spring ([9b7579a](https://github.com/tolgee/tolgee-platform/commit/9b7579afb85676f487403078a19ee10d890fe713))

## [2.19.1](https://github.com/tolgee/tolgee-platform/compare/v2.19.0...v2.19.1) (2022-04-28)


### Bug Fixes

* theme color to match topbar ([303fdd3](https://github.com/tolgee/tolgee-platform/commit/303fdd39b1f4938befa22dd70a8cdc71d9a7161b))

# [2.19.0](https://github.com/tolgee/tolgee-platform/compare/v2.18.3...v2.19.0) (2022-04-26)


### Features

* Dark mode ([1cd90b8](https://github.com/tolgee/tolgee-platform/commit/1cd90b85de388ea7d3115514f17b26988a7becac))

## [2.18.3](https://github.com/tolgee/tolgee-platform/compare/v2.18.2...v2.18.3) (2022-04-22)


### Bug Fixes

* JS integration guide ([f3bb0b8](https://github.com/tolgee/tolgee-platform/commit/f3bb0b84ef29c485337acb18323c7a2c0d1842eb))

## [2.18.2](https://github.com/tolgee/tolgee-platform/compare/v2.18.1...v2.18.2) (2022-04-20)


### Bug Fixes

* Screenshots gallery shrink ([7ff04db](https://github.com/tolgee/tolgee-platform/commit/7ff04db63f663feac499a6356619021658f02d3d))

## [2.18.1](https://github.com/tolgee/tolgee-platform/compare/v2.18.0...v2.18.1) (2022-04-20)


### Bug Fixes

* Mui5 updgrade bugs ([3741d94](https://github.com/tolgee/tolgee-platform/commit/3741d94deb441bfa9e96224db9a447a31c0c7c40))

# [2.18.0](https://github.com/tolgee/tolgee-platform/compare/v2.17.0...v2.18.0) (2022-04-20)


### Features

* Make TM/MT tools hover styling nicer ([17c395b](https://github.com/tolgee/tolgee-platform/commit/17c395b4df75f005317f91d1645d2f081f6b9149))

# [2.17.0](https://github.com/tolgee/tolgee-platform/compare/v2.16.3...v2.17.0) (2022-04-19)


### Features

* upgrade to mui5 ([b37c2b3](https://github.com/tolgee/tolgee-platform/commit/b37c2b3aad43444fbbcf872bc35b7137649949f4))

## [2.16.3](https://github.com/tolgee/tolgee-platform/compare/v2.16.2...v2.16.3) (2022-04-18)


### Bug Fixes

* .po import with carriage return ([6b9f096](https://github.com/tolgee/tolgee-platform/commit/6b9f09600d0dc46f4e4927ddcda23e06de4732ef))

## [2.16.2](https://github.com/tolgee/tolgee-platform/compare/v2.16.1...v2.16.2) (2022-04-18)


### Bug Fixes

* Export > key name starts with delimiter Closes [#1072](https://github.com/tolgee/tolgee-platform/issues/1072) ([c9b63ad](https://github.com/tolgee/tolgee-platform/commit/c9b63ad3db6eb4eac04f34b10c3187132124d273))

## [2.16.1](https://github.com/tolgee/tolgee-platform/compare/v2.16.0...v2.16.1) (2022-04-07)


### Bug Fixes

* Fix import issues. Closes [#1069](https://github.com/tolgee/tolgee-platform/issues/1069) ([81f49db](https://github.com/tolgee/tolgee-platform/commit/81f49dbf5e7901efc1517ad12402e47386557b9d))

# [2.16.0](https://github.com/tolgee/tolgee-platform/compare/v2.15.2...v2.16.0) (2022-04-05)


### Features

* auto hide topbar and filters sticky ([fb455ff](https://github.com/tolgee/tolgee-platform/commit/fb455ffd02ed6367f6e76be9f6113ef1671fd2c5))

## [2.15.1](https://github.com/tolgee/tolgee-platform/compare/v2.15.0...v2.15.1) (2022-04-04)


### Bug Fixes

* Fix complex update permission checking ([b68b417](https://github.com/tolgee/tolgee-platform/commit/b68b417cf8e7e109993d93293001ef0ff13e3064))
* User id not set for OpenReplay ([e85e6fc](https://github.com/tolgee/tolgee-platform/commit/e85e6fc6869b097f64b8abc5d32e004a97b67bd9))

# [2.15.0](https://github.com/tolgee/tolgee-platform/compare/v2.14.1...v2.15.0) (2022-04-04)


### Bug Fixes

* Error when out of credits ([d4c8718](https://github.com/tolgee/tolgee-platform/commit/d4c8718cae9c9a9a724b278ee0235c44513dea9f))


### Features

* Add German translations ([f22a07e](https://github.com/tolgee/tolgee-platform/commit/f22a07e04fc838d4f0c57f9fe10552abd3a74373))

## [2.14.1](https://github.com/tolgee/tolgee-platform/compare/v2.14.0...v2.14.1) (2022-03-31)


### Bug Fixes

* disable revoke button when user is organization owner ([5018630](https://github.com/tolgee/tolgee-platform/commit/5018630f80489d546269066e81f9a7cb355c8405))

# [2.14.0](https://github.com/tolgee/tolgee-platform/compare/v2.13.5...v2.14.0) (2022-03-29)


### Bug Fixes

* update tolgee dependencies ([b9b3b2d](https://github.com/tolgee/tolgee-platform/commit/b9b3b2d23be2990cbd8e21b57408e840cea66835))


### Features

* Translate permissions for specific language [#919](https://github.com/tolgee/tolgee-platform/issues/919) ([e1d4b02](https://github.com/tolgee/tolgee-platform/commit/e1d4b0231acbc9a68d4bb7eeb5ac759572489de5))

## [2.13.5](https://github.com/tolgee/tolgee-platform/compare/v2.13.4...v2.13.5) (2022-03-29)


### Bug Fixes

* Change login username label to email ([eec956c](https://github.com/tolgee/tolgee-platform/commit/eec956c3520f4076422d5407c9db02b47eed7d8c))
* Google translator always suggests input ([a504dae](https://github.com/tolgee/tolgee-platform/commit/a504dae095117a8dd05b97447a22d55750ebd8eb))

## [2.13.4](https://github.com/tolgee/tolgee-platform/compare/v2.13.3...v2.13.4) (2022-03-29)


### Bug Fixes

* Error on translation to the same language. ([fd3f497](https://github.com/tolgee/tolgee-platform/commit/fd3f497c5012c2527c7f5248fa5d6a7474688182))

## [2.13.3](https://github.com/tolgee/tolgee-platform/compare/v2.13.2...v2.13.3) (2022-03-29)


### Bug Fixes

* update docs when ui is auto included ([0e71f62](https://github.com/tolgee/tolgee-platform/commit/0e71f6261239f6890de42fa817a600065e0978eb))

## [2.13.2](https://github.com/tolgee/tolgee-platform/compare/v2.13.1...v2.13.2) (2022-03-28)


### Bug Fixes

* Log "Creating initial user..." only when the user doesn't exist, and it is relly being created ([ea69bde](https://github.com/tolgee/tolgee-platform/commit/ea69bde24d3f555525bbaefcfade6547ce363343))

# [2.13.0](https://github.com/tolgee/tolgee-platform/compare/v2.12.5...v2.13.0) (2022-03-24)


### Bug Fixes

* Export fixes ([2c71070](https://github.com/tolgee/tolgee-platform/commit/2c71070dfb63db9cde4a29d7cf755ca607e80ab3))
* Import issue value too long ([5f1c65f](https://github.com/tolgee/tolgee-platform/commit/5f1c65fc58eac3dbc1a9620ec036b37cc75f0b7d))


### Features

* Upgrade tolgee integrations ([d1640fb](https://github.com/tolgee/tolgee-platform/commit/d1640fb6c2ba3f87455d41138375e83f120b57e5))

## [2.12.5](https://github.com/tolgee/tolgee-platform/compare/v2.12.4...v2.12.5) (2022-03-22)


### Bug Fixes

* Danger zone alignment on small screens ([b997391](https://github.com/tolgee/tolgee-platform/commit/b99739150efef0773b80f83f2e69b9452bb6dc3b))

## [2.12.4](https://github.com/tolgee/server/compare/v2.12.3...v2.12.4) (2022-03-21)


### Bug Fixes

* Clean up dependencies ([e7696ef](https://github.com/tolgee/server/commit/e7696ef9e566d384ca3108c59bc497466f42a838))

## [2.12.3](https://github.com/tolgee/server/compare/v2.12.2...v2.12.3) (2022-03-21)


### Bug Fixes

* User can cannot change their own permission ([79cc46e](https://github.com/tolgee/server/commit/79cc46e3230dc72077f9268de3c8fe90e48edc8f))

## [2.12.2](https://github.com/tolgee/server/compare/v2.12.1...v2.12.2) (2022-03-18)


### Bug Fixes

* Import issues ([e01effe](https://github.com/tolgee/server/commit/e01effe691e10ae9e7e06aa9c5bdfa6eb20d63d5))

## [2.12.1](https://github.com/tolgee/server/compare/v2.12.0...v2.12.1) (2022-03-18)


### Bug Fixes

* Default primary service was not respected, Google Translate was returning HTML entities ([9871d44](https://github.com/tolgee/server/commit/9871d441738467a0d6225e42197ecb56467d6d72))

# [2.12.0](https://github.com/tolgee/server/compare/v2.11.0...v2.12.0) (2022-03-17)


### Features

* Translation history - Backend ([c7c4312](https://github.com/tolgee/server/commit/c7c43129866b543aa93e0f52ea905b62747cf0e8))
* Translation history - Closes [#913](https://github.com/tolgee/server/issues/913) ([cedd6c3](https://github.com/tolgee/server/commit/cedd6c30d71540b834dd9259b4772723d746a779))

# [2.11.0](https://github.com/tolgee/server/compare/v2.10.0...v2.11.0) (2022-03-15)


### Bug Fixes

* Migrate also Translation audit table because of removed states ([423d228](https://github.com/tolgee/server/commit/423d228ea9e4b5747ba57a6321a5dab65511a0f4))


### Features

* Add loading to tranlsation tools and improve layout when mt is disabled ([1cd239b](https://github.com/tolgee/server/commit/1cd239b2ebe2f3039f1ccb50bac62a9d9365e5a4))

# [2.10.0](https://github.com/tolgee/server/compare/v2.9.3...v2.10.0) (2022-03-15)


### Bug Fixes

* Export order, structuring, collisions, scoping bugs ([295eaba](https://github.com/tolgee/server/commit/295eaba33ae0e25da2fd508f6f3b3da42d0bd606))


### Features

* Machine Translations, Translation Memory, Auto Translation - Frontend and Improvements ([8058deb](https://github.com/tolgee/server/commit/8058deb8e122f700bd08a0644ed858b3ee5a5644))

## [2.9.3](https://github.com/tolgee/server/compare/v2.9.2...v2.9.3) (2022-03-12)


### Bug Fixes

* Exported JSON formatting ([fc1ad8e](https://github.com/tolgee/server/commit/fc1ad8e7b471e8cea894769f0629becb5d9b3663))

## [2.9.2](https://github.com/tolgee/server/compare/v2.9.1...v2.9.2) (2022-03-10)


### Bug Fixes

* Fix path in translation updating task ([dc33caf](https://github.com/tolgee/server/commit/dc33caff5c8a7b1cf2ef82ee0210b5826d55471c))
* Fix path in translation updating task ([b6342ad](https://github.com/tolgee/server/commit/b6342adc147252bbec9561343b01720e41e5e32d))

## [2.9.1](https://github.com/tolgee/server/compare/v2.9.0...v2.9.1) (2022-03-10)


### Bug Fixes

* Svelte guide default value ([67bd9be](https://github.com/tolgee/server/commit/67bd9be3bf31b2fd05e826038cd706067d764d79))

# [2.9.0](https://github.com/tolgee/server/compare/v2.8.1...v2.9.0) (2022-03-09)


### Bug Fixes

* **Export:** language full names ([98aac99](https://github.com/tolgee/server/commit/98aac998d0e9fe3ebe4679e41325886f4d1b99df))
* Export Untranslated values ([92dab44](https://github.com/tolgee/server/commit/92dab4463c26434451beb8adee41c920cade7598))


### Features

* Configurable export ([8f956f2](https://github.com/tolgee/server/commit/8f956f207f5aa83d259e770b84ccf6912be520fc))

## [2.8.1](https://github.com/tolgee/server/compare/v2.8.0...v2.8.1) (2022-03-08)


### Bug Fixes

* Display correctly comments in state "RESOLUTION_NOT_NEEDED" ([425b8d0](https://github.com/tolgee/server/commit/425b8d01773589b1e125516068ff89a486435b95))

# [2.8.0](https://github.com/tolgee/server/compare/v2.7.2...v2.8.0) (2022-03-08)


### Bug Fixes

* Comments avatar ([fd1166a](https://github.com/tolgee/server/commit/fd1166a30699e70bd09343d9fac8c8393c942c07))


### Features

* Add comments resolution ([8b0a2c3](https://github.com/tolgee/server/commit/8b0a2c346dffa663c79da0b975510f46ceb36a22))

## [2.7.2](https://github.com/tolgee/server/compare/v2.7.1...v2.7.2) (2022-03-04)


### Bug Fixes

* Project and Organization avatar -> initials ([e01c41b](https://github.com/tolgee/server/commit/e01c41bba62bf7c9f499c53ed6b78fb3fd4b9606))

## [2.7.1](https://github.com/tolgee/server/compare/v2.7.0...v2.7.1) (2022-03-03)


### Bug Fixes

* Allow single file export ([37e0c45](https://github.com/tolgee/server/commit/37e0c4544680b6d6542b2bfcda1cf2571615cbd9))

# [2.6.0](https://github.com/tolgee/server/compare/v2.5.0...v2.6.0) (2022-03-02)


### Features

* Rate Limits disabling using externalized prop ([c70fc10](https://github.com/tolgee/server/commit/c70fc103b1ef5c6e24140e039ff28f95445bf6c8))

# [2.5.0](https://github.com/tolgee/server/compare/v2.4.0...v2.5.0) (2022-03-02)


### Bug Fixes

* Remove db startup population internal option ([c108306](https://github.com/tolgee/server/commit/c1083062a934acff2129c61dca20f6e5b9716c0a))


### Features

* Avatars ([6c10f48](https://github.com/tolgee/server/commit/6c10f48d73ab2493c3bbb349e6895cc8754ed3df))

# [2.4.0](https://github.com/tolgee/server/compare/v2.3.3...v2.4.0) (2022-02-23)


### Features

* Add number of unresolved tags to translations endpoint ([7d99456](https://github.com/tolgee/server/commit/7d99456fb6080f44aa4fcaa25f95481141c3cffd))

## [2.3.3](https://github.com/tolgee/server/compare/v2.3.2...v2.3.3) (2022-02-12)


### Bug Fixes

* update tolgee lib ([0d09b19](https://github.com/tolgee/server/commit/0d09b197ef607f02bb14caddb7e972675599cdc9))

## [2.3.2](https://github.com/tolgee/server/compare/v2.3.1...v2.3.2) (2022-02-11)


### Bug Fixes

* Sanitize api keys for OpenReplay, fix user identification ([76126af](https://github.com/tolgee/server/commit/76126afa0b248664cb9154b61e93e217975ca7f6))

## [2.3.1](https://github.com/tolgee/server/compare/v2.3.0...v2.3.1) (2022-02-10)


### Bug Fixes

* Fix data-cy webpack plugin ([409be12](https://github.com/tolgee/server/commit/409be1237985b47450f1fd810c5c5980a452e3cc))

# [2.3.0](https://github.com/tolgee/server/compare/v2.2.1...v2.3.0) (2022-01-31)


### Features

* Setup open-replay TG-466 ([ad50ec4](https://github.com/tolgee/server/commit/ad50ec45c4a37d4d6c19af36c617da2d8197dc9d))

## [2.2.1](https://github.com/tolgee/server/compare/v2.2.0...v2.2.1) (2022-01-29)


### Bug Fixes

* Update Spring and other deps & cleanup TG-492 ([e97afa4](https://github.com/tolgee/server/commit/e97afa4dec4a5e628a43d5d5d33d5bbc448b12f2))

# [2.2.0](https://github.com/tolgee/server/compare/v2.1.3...v2.2.0) (2022-01-28)


### Features

* Connect to SendInBlueApi TG-477 & fix Sentry logging ([588649f](https://github.com/tolgee/server/commit/588649f1399076416b2364304116b62e41ac1af7))

## [2.1.3](https://github.com/tolgee/server/compare/v2.1.2...v2.1.3) (2022-01-27)


### Bug Fixes

* Fix MT configuration change TG-490 ([2d5e25a](https://github.com/tolgee/server/commit/2d5e25a7e41507420f69d92d7ff1b34f87912fbc))
* Remove tags from parameters TG-473 ([185fcb8](https://github.com/tolgee/server/commit/185fcb829cb8d215b506310934a544878bd751c7))

## [2.1.2](https://github.com/tolgee/server/compare/v2.1.1...v2.1.2) (2022-01-20)


### Bug Fixes

* Fix apiUrl in integration guides TG-474 ([57e3cb7](https://github.com/tolgee/server/commit/57e3cb78162786b62f44fe615cc48942188947f2))

## [2.1.1](https://github.com/tolgee/server/compare/v2.1.0...v2.1.1) (2022-01-19)


### Bug Fixes

* **machine translations:** minor fixes TG-471 ([b0388f1](https://github.com/tolgee/server/commit/b0388f1a5c3f9df79a356be6bce5429a73d30c57))

# [2.1.0](https://github.com/tolgee/server/compare/v2.0.1...v2.1.0) (2022-01-19)


### Features

* New Exports Backend TG-461 ([9da99e6](https://github.com/tolgee/server/commit/9da99e62484657bc5f7b7f42116010d258bc5f13))

## [2.0.1](https://github.com/tolgee/server/compare/v2.0.0...v2.0.1) (2022-01-17)


### Bug Fixes

* Examples with html tags not working TG-465 ([d3ff03c](https://github.com/tolgee/server/commit/d3ff03c47e8b3a0a2731ef63d242b4c24127fbea))

# [2.0.0](https://github.com/tolgee/server/compare/v1.11.1...v2.0.0) (2022-01-07)


### Features

* Machine translations & Translation memory TG-431 ([3eb78b6](https://github.com/tolgee/server/commit/3eb78b6d527ef7de922df8946658a78bd041c793))


### BREAKING CHANGES

* Dropped support of H2 db

## [1.11.1](https://github.com/tolgee/server/compare/v1.11.0...v1.11.1) (2021-12-21)


### Bug Fixes

* Fix webapp menu TG-457 ([3a61801](https://github.com/tolgee/server/commit/3a61801eca9591bbf1050dddace04e3a1da39215))

# [1.11.0](https://github.com/tolgee/server/compare/v1.10.0...v1.11.0) (2021-12-18)


### Features

* update to tolgee 3 ([b707fdb](https://github.com/tolgee/server/commit/b707fdb7f6559803c78ad530fd573700f58b15eb))

# [1.10.0](https://github.com/tolgee/server/compare/v1.9.1...v1.10.0) (2021-11-26)


### Features

* Enable French and Spanish TG-426 ([33eab56](https://github.com/tolgee/server/commit/33eab56e603892ab518e7a3aee97ed95fc34ad70))

## [1.9.1](https://github.com/tolgee/server/compare/v1.9.0...v1.9.1) (2021-11-24)


### Bug Fixes

* Fix imported keys too long TG-373 ([5f7ecaf](https://github.com/tolgee/server/commit/5f7ecaf820f2b3de465871f7b12788221b6e12ea))

# [1.9.0](https://github.com/tolgee/server/compare/v1.8.3...v1.9.0) (2021-11-24)


### Features

* Nicer user avatar TG-392 ([5712de0](https://github.com/tolgee/server/commit/5712de03f29f030b0e87054db98e67a93dea2322))

## [1.8.3](https://github.com/tolgee/server/compare/v1.8.2...v1.8.3) (2021-11-23)


### Bug Fixes

* Screenshot filters won't reduce total keys count TG-384 ([0aa0bd2](https://github.com/tolgee/server/commit/0aa0bd2073f3b52a4d6abad02da3d83d87b3bcf5))

## [1.8.2](https://github.com/tolgee/server/compare/v1.8.1...v1.8.2) (2021-11-22)


### Bug Fixes

* Fix intermittent tests TG-414 ([e182679](https://github.com/tolgee/server/commit/e182679fc4dc7efdbfd164c215b1b387ab17d1c5))

## [1.8.1](https://github.com/tolgee/server/compare/v1.8.0...v1.8.1) (2021-11-22)


### Bug Fixes

* Infinite request loop when backend returns 500 or empty response TG-410 ([7e6475a](https://github.com/tolgee/server/commit/7e6475abfa926d9c3cb70bb6c64e71a1b6a8a5cd))

# [1.8.0](https://github.com/tolgee/server/compare/v1.7.1...v1.8.0) (2021-11-22)


### Features

* Server modularization and rate limits TG-407 ([85b0ab1](https://github.com/tolgee/server/commit/85b0ab1025c261e9dde2809391069e937796e220))

## [1.7.1](https://github.com/tolgee/server/compare/v1.7.0...v1.7.1) (2021-11-18)


### Bug Fixes

* Fix H6 font-family TG-411 ([107598e](https://github.com/tolgee/server/commit/107598e34e8de1a7f3dc99402f50b2f1f7e6fe75))

# [1.7.0](https://github.com/tolgee/server/compare/v1.6.0...v1.7.0) (2021-11-18)


### Features

* Gatsby docs and server integration guides to use gatsby-plugin-intl TG-404 ([24d60fb](https://github.com/tolgee/server/commit/24d60fb06fea0246d8c5981d811250a598f6ddf4))

# [1.6.0](https://github.com/tolgee/server/compare/v1.5.0...v1.6.0) (2021-11-18)


### Features

* add integration guide for vue ([29fabaf](https://github.com/tolgee/server/commit/29fabafc9d6f66632ac33f767836ab95ce39795c))

# [1.5.0](https://github.com/tolgee/server/compare/v1.4.4...v1.5.0) (2021-11-14)


### Features

* Svelte integration TG-380 ([6c44f72](https://github.com/tolgee/server/commit/6c44f721a97015b676e8bb1c7c5b5557c822f67c))

## [1.4.4](https://github.com/tolgee/server/compare/v1.4.3...v1.4.4) (2021-11-11)


### Bug Fixes

* context selector type ([2b97d34](https://github.com/tolgee/server/commit/2b97d34b64541bdeccf77e4928523e490856ad51))

## [1.4.3](https://github.com/tolgee/server/compare/v1.4.2...v1.4.3) (2021-11-08)


### Bug Fixes

* Fix empty list mouse blur ([f239f96](https://github.com/tolgee/server/commit/f239f96f2b84aa6eae869b1f6335b6936dd2107f))
* Translations order based on selection not as returned from API ([5320924](https://github.com/tolgee/server/commit/53209240236698fe21afaed8c8bfdb3f4a20915c))

## [1.4.2](https://github.com/tolgee/server/compare/v1.4.1...v1.4.2) (2021-11-05)


### Bug Fixes

* UX fixes TG-375 ([1143ef9](https://github.com/tolgee/server/commit/1143ef95335c8188b6c023b6a6074e094e600842))

## [1.4.1](https://github.com/tolgee/server/compare/v1.4.0...v1.4.1) (2021-11-04)


### Bug Fixes

* Empty list support loading spinner ([8b507af](https://github.com/tolgee/server/commit/8b507af86e6b82bf35ec54f7c48ce2c9ed921481))

# [1.4.0](https://github.com/tolgee/server/compare/v1.3.12...v1.4.0) (2021-11-04)


### Features

* Server startup import TG-381 ([811c14e](https://github.com/tolgee/server/commit/811c14ee77aadf32ac0259c521237535c2b7dff5))

## [1.3.12](https://github.com/tolgee/server/compare/v1.3.11...v1.3.12) (2021-10-28)


### Bug Fixes

* Translations fetching on every keystroke fixed ([53cd885](https://github.com/tolgee/server/commit/53cd885e29d8f095ea88720b248f27052f24dcf5))

## [1.3.11](https://github.com/tolgee/server/compare/v1.3.10...v1.3.11) (2021-10-26)


### Bug Fixes

* Set base language input to default value TG-368 ([91b7ec4](https://github.com/tolgee/server/commit/91b7ec4293c3ddeef83e70f6caf045492553d79f))

## [1.3.10](https://github.com/tolgee/server/compare/v1.3.9...v1.3.10) (2021-10-25)


### Bug Fixes

* UI optimization - fonts, typo, sizes TG-330 ([8389b4f](https://github.com/tolgee/server/commit/8389b4f74e6d95fdf2e88b6005eb818606108a22))

## [1.3.9](https://github.com/tolgee/server/compare/v1.3.8...v1.3.9) (2021-10-25)


### Bug Fixes

* bar and icons on the right TG-338 ([703e776](https://github.com/tolgee/server/commit/703e776a05bb6ba6ee412f50f5d9eccdc5b59a10))

## [1.3.8](https://github.com/tolgee/server/compare/v1.3.7...v1.3.8) (2021-10-21)


### Bug Fixes

* Blank page cosmetics & picture TG-304 ([01dcc3c](https://github.com/tolgee/server/commit/01dcc3c9e09aff4d37be06f7d075f35f8ae21244))

## [1.3.7](https://github.com/tolgee/server/compare/v1.3.6...v1.3.7) (2021-10-20)


### Bug Fixes

* Missing .VERSION in released .jar ([d22dc6c](https://github.com/tolgee/server/commit/d22dc6c5d8beb424afd84f77aa7efbeb1225b053))

## [1.3.6](https://github.com/tolgee/server/compare/v1.3.5...v1.3.6) (2021-10-19)


### Bug Fixes

* Search component optimalization TG-336 ([b4a88f3](https://github.com/tolgee/server/commit/b4a88f32d0f5bc0fd58408f00ce326eabc3f2262))

## [1.3.5](https://github.com/tolgee/server/compare/v1.3.4...v1.3.5) (2021-10-18)


### Bug Fixes

* Translations - update confirmation behavior TG-350 ([52b5abf](https://github.com/tolgee/server/commit/52b5abfac86367c3c53a9cf7e0dbb08d9fdf1729))

## [1.3.4](https://github.com/tolgee/server/compare/v1.3.3...v1.3.4) (2021-10-18)


### Bug Fixes

* Center elements on project list page TG-309 ([4fab2c7](https://github.com/tolgee/server/commit/4fab2c7a0c645946edd80645c8cc30e3a62cadb9))

## [1.3.2](https://github.com/tolgee/server/compare/v1.3.1...v1.3.2) (2021-10-18)


### Bug Fixes

* Add parameter name to editor plural cases preview TG-295 ([23f9ae1](https://github.com/tolgee/server/commit/23f9ae1894ab4a51b10536ee93b69e8b3144639e))
* Longer Project Owner field TG-300 ([1f14a2f](https://github.com/tolgee/server/commit/1f14a2f081ce0eff59654df11a2bc1fcff17c49b))

## [1.3.1](https://github.com/tolgee/server/compare/v1.3.0...v1.3.1) (2021-10-15)


### Bug Fixes

* Remove table view columns sorting TG-364 ([433145a](https://github.com/tolgee/server/commit/433145a843d780fa4131b2e896024f6257ad7d80))

# [1.3.0](https://github.com/tolgee/server/compare/v1.2.2...v1.3.0) (2021-10-15)


### Bug Fixes

* Add tooltips to all actions in translation view TG-347 ([0ea23b2](https://github.com/tolgee/server/commit/0ea23b2d2ff4ae35c1218a70e75a847aa00b80c1))


### Features

* Upgrade tolgee-js and minor fixes ([313d6cf](https://github.com/tolgee/server/commit/313d6cf308be13b29a6420c76944420b1542cce3))

## [1.2.2](https://github.com/tolgee/server/compare/v1.2.1...v1.2.2) (2021-10-15)


### Bug Fixes

* Remove sentry enabled from properties TG-365 ([2ddcaea](https://github.com/tolgee/server/commit/2ddcaeae2b5c984b49140b56eefc478c80352b46))
* Unexpected error on unathorized TG-351 ([d1564fc](https://github.com/tolgee/server/commit/d1564fc62e9b310978b6cc9ef7f007864402ea37))

## [1.2.1](https://github.com/tolgee/server/compare/v1.2.0...v1.2.1) (2021-10-14)


### Bug Fixes

* API key list is not refreshed after API key delete TG-359 ([ea8ef72](https://github.com/tolgee/server/commit/ea8ef722da017b7f1febbfb68230d87e2fdfabc0))

# [1.2.0](https://github.com/tolgee/server/compare/v1.1.2...v1.2.0) (2021-10-13)


### Features

* Add terms of use check TG-348 ([5ea1962](https://github.com/tolgee/server/commit/5ea1962f9e9de41d606d46b2c4b5a40b299b31d1))

## [1.1.2](https://github.com/tolgee/server/compare/v1.1.1...v1.1.2) (2021-10-12)


### Bug Fixes

* API key scopes are not checked for screenshot manipulation TG-354 ([0149507](https://github.com/tolgee/server/commit/0149507721d6ff2576b64c50beaf71e604deaa12))

## [1.1.1](https://github.com/tolgee/server/compare/v1.1.0...v1.1.1) (2021-10-12)


### Bug Fixes

* Uploaded images are not deleted periodically TG-353 ([c213093](https://github.com/tolgee/server/commit/c2130932a609039aba14b2a1744938f58f0a9830))
* Wrong fileUrl is returned when absolute URL is provided TG-352 ([de90753](https://github.com/tolgee/server/commit/de90753f42d42df8372bdda70dee0ba888705f28))

# [1.1.0](https://github.com/tolgee/server/compare/v1.0.0...v1.1.0) (2021-10-08)


### Features

* Return screenshots with translations TG-349 ([00daf8d](https://github.com/tolgee/server/commit/00daf8ddfb51004696282713a3bcb9705570881b))

# 1.0.0 (2021-10-07)


### Bug Fixes

* Add registration captcha TG-31 ([2fd644f](https://github.com/tolgee/server/commit/2fd644f78c084b6db9ac99e1165a43aee959d4af))
* Add version to the banner and UI TG-237 ([c5f8452](https://github.com/tolgee/server/commit/c5f8452dfe81d5de0f19c6896faaca2178ac243c))
* Background of base view TG-216 ([2784bef](https://github.com/tolgee/server/commit/2784bef91075f9cd2fe082b14e417c8de55994f2))
* Background of hovered translation TG-217 ([def92ea](https://github.com/tolgee/server/commit/def92ea93fd0164b9b054ba5ab88047e0f52e7d3))
* comments layout not working in safari fix ([b5c1977](https://github.com/tolgee/server/commit/b5c19774a67a56c58fc1a8abf954e7c7a34546d7))
* Comments should be preformatted TG-299 ([2437e5a](https://github.com/tolgee/server/commit/2437e5a5391115c2df9b5159ad69a8960630be25))
* Comments UX updates TG-292 ([7a23778](https://github.com/tolgee/server/commit/7a23778d0fac8bbd50dc89e5aacfe18e78bd9d7c))
* Concept of the help for keyboard shortcuts TG-297 ([cf57858](https://github.com/tolgee/server/commit/cf578585d28beab2aacc32c1fc8d4435216c2c3c))
* Cursor is returning unrelevant results when searching and going to second page TG-287 ([015a906](https://github.com/tolgee/server/commit/015a9060f1eddfa6ca04b1ab060a2b9edb86911a))
* Dashboard clickable everywhere TG-262 ([e9d95d3](https://github.com/tolgee/server/commit/e9d95d30b76a2a6762c93aae1785aee9e857c389))
* Disable spellcheck on key TG-273 ([a2ac781](https://github.com/tolgee/server/commit/a2ac781bdccbe7154504932a6b5192dfb4e68a8c))
* Filter select text too long TG-222 ([ef919b4](https://github.com/tolgee/server/commit/ef919b4fbb09adb66baef3d7158a2c86b2ebdb75))
* fit github button regardless the translation on button ([6d4d0c0](https://github.com/tolgee/server/commit/6d4d0c0ba7d06c5d8b1e6ef03cb39f62a39caef7))
* Fix base form validation and loading TG-245 ([06fe534](https://github.com/tolgee/server/commit/06fe5349d0156e51dbd73af10eb1b4d96e77e2dd))
* Fix comment bugs TG-255 ([2808f98](https://github.com/tolgee/server/commit/2808f98d2f28c109f942d6469654dca236e43068))
* Fix dashboard legend percent counter TG-238 ([d60bc0b](https://github.com/tolgee/server/commit/d60bc0b887156af30b983dc451bcbef297cda4f5))
* Fix intermittent tests TG-289 ([0da35a2](https://github.com/tolgee/server/commit/0da35a22b87eacbe0b9615bb4a208ea7082bff24))
* Fix project creation language validation TG-244 ([7bdd00e](https://github.com/tolgee/server/commit/7bdd00e27e50491c18d3a5c9a31118fc3b054c22))
* Fix state UNTRANSLATED TG-282 ([c689ef8](https://github.com/tolgee/server/commit/c689ef88741b6971c1165926ac1325cb2b7e520f))
* Fix tag creation & keyMeta exception TG-279 ([23220f9](https://github.com/tolgee/server/commit/23220f9b046948858682ed8573ca57a776f97fd9))
* Fix tag creation in safari and firefox TG-248 ([9a2b3d7](https://github.com/tolgee/server/commit/9a2b3d7741026e170ec9ad1493a91cbedde4d156))
* fix tests TG-201 ([e009686](https://github.com/tolgee/server/commit/e009686b2368c07ca73fef020f9e6093033b5bbe))
* fix too many tags requests ([b37f082](https://github.com/tolgee/server/commit/b37f082b87a1e4e1109366a282be016b77d0f187))
* Fix universal flag TG-211 ([a09903a](https://github.com/tolgee/server/commit/a09903a7b55f5d0b7c28b46eb5bceffbbef77ba9))
* Hiding menu jumping TG-312 ([107fe1b](https://github.com/tolgee/server/commit/107fe1b43947b694f7ed56a4822714b841030c8a))
* Key count toolbar is visible when few keys TG-283 ([db42e13](https://github.com/tolgee/server/commit/db42e1372bdbe6d0efff8a2875994e50eb7a3d93))
* page disappearing when lazy loading ([71d60af](https://github.com/tolgee/server/commit/71d60af04c09af940a42a85886225ee0680c917e))
* Screenshot window aligning text TG-311 ([7449a06](https://github.com/tolgee/server/commit/7449a0640bcaab4914c0659970687ca83dbd63a9))
* Server getKeyTranslations ignores translation with same text TG-208 ([91662a4](https://github.com/tolgee/server/commit/91662a478394dbfea6723ab9be9d05595331f507))
* translations filters test ([d34646d](https://github.com/tolgee/server/commit/d34646d43ed1e4dedb9fc02289b6b733dea5d1d0))
* translations multiline crop not working on menu collapse ([5b04011](https://github.com/tolgee/server/commit/5b04011bb688f0644ac9f494e5e949c055311273))
* Use Material Link component for links in Login view TG-328 ([2dfbf7e](https://github.com/tolgee/server/commit/2dfbf7edb52b9ced792d2dcd8037cc5d240609b6))
* **backend:** filter by multiple tags TG-268 ([4f3b05f](https://github.com/tolgee/server/commit/4f3b05ffdd335e7d0b3ad334ebab294a04f1f94a))
* **backend:** Fix translations view total count TG-278 ([b9b7be2](https://github.com/tolgee/server/commit/b9b7be262b09be5c1ade5c32a70f9e68bc93d010))
* **deps:** AbstractHandler is handling single text node twice TG-206 ([2a89f63](https://github.com/tolgee/server/commit/2a89f63438cebbba3ae23f1d6ae1fdd144d98f1d))
* **deps:** AbstractHandler is handling single text node twice TG-206 ([e49cdd9](https://github.com/tolgee/server/commit/e49cdd9568f1c94df3c698232cf22525d94057a3))
* **filter:** Fix filter by state TG-239 ([adae02a](https://github.com/tolgee/server/commit/adae02ac7cb304bcceac278bebd57ba11d1f3e9c))
* **i18n:** Fix tests after i18n review TG-233 ([cbe66f0](https://github.com/tolgee/server/commit/cbe66f0694efe617efffacbb49a68032cc2d75c6))
* **import:** Fix 500 on import application ([27a3fa1](https://github.com/tolgee/server/commit/27a3fa10a88bc991af66a159707fa45e2d9aebbb))
* **import:** Let import expire in 2 hours TG-127 ([db1ad63](https://github.com/tolgee/server/commit/db1ad63e969e572a892d3cc82e1256949c02518c))
* **logo:** Update Tolgee Logo TG-225 ([cf42cb6](https://github.com/tolgee/server/commit/cf42cb633894d4254a8caffd8d8ee88182072ec1))
* **organizations:** Get all projects with ID 404 ([fa5df98](https://github.com/tolgee/server/commit/fa5df98f296441922ab81b2ee739a6e8fab46c55))
* **preview:** Fix preview workflow ([c8df7a8](https://github.com/tolgee/server/commit/c8df7a84918a02bd06a3e626f4ffb5bc714d10b5))
* **server:** Update Tolgee Deps TG-290 ([137b47b](https://github.com/tolgee/server/commit/137b47b87976a88adec89deb8394029000442af9))
* **single key edit view:** URL is not changed after key edit TG-284 ([def4050](https://github.com/tolgee/server/commit/def4050ee566015094114225c695d327ccafc14e))
* **Socket:** add language to translation events TG-230 ([034f923](https://github.com/tolgee/server/commit/034f923e0deba945128924defd76d0f8ee093d8a))
* **TranslationCell:** fix controls at the bottom of the cell ([016fea5](https://github.com/tolgee/server/commit/016fea5e4e50a392eca77eb003e04007d4e1ad0b))
* Github scope query param ([8eb2d7e](https://github.com/tolgee/server/commit/8eb2d7e1124c2ad5152702f94478dfb83df3c48e))
* Github scope query param ([#596](https://github.com/tolgee/server/issues/596)) ([d832571](https://github.com/tolgee/server/commit/d832571b4de047771fb1000842d590b78ffde52e))
* Show more fraction digits in project list legend TG-221 ([1e651ff](https://github.com/tolgee/server/commit/1e651fff8ff60c6d1d4dd518436b03b54a909f4c))
* **languages:** Fix languages issues (TG-151) ([#587](https://github.com/tolgee/server/issues/587)) ([8b02e3e](https://github.com/tolgee/server/commit/8b02e3e87e0b80088b26a7d47bb371312cd45752))
* **organizations:** Fix 500 on accept organization ([58a2c0a](https://github.com/tolgee/server/commit/58a2c0af6e2b0eacfebb595a0d997db1d14409a0))
* **ProjectsMenu:** menu items route matching ([1e523ee](https://github.com/tolgee/server/commit/1e523ee26b9d2576384fc185476b5afc1a310110))
* **socket:** Fix redis repositories warnings ([f0537ea](https://github.com/tolgee/server/commit/f0537ea776e2835d8ff14f3b5914f1e695b1bf9c))
* **sockets:** Add allowedTransports to publicConfiguration ([a34eb56](https://github.com/tolgee/server/commit/a34eb5656701ce8364b5535fedc89b2d4e8656bf))
* **test:** Fix intermittent test ([7769c6d](https://github.com/tolgee/server/commit/7769c6d20658368683ae1a7087c3cb27331f093d))
* **translations:** 500 on new translations endpoint TG-174 ([7d8045b](https://github.com/tolgee/server/commit/7d8045ba034c74b1149d6cca789f2c110f5b4325))
* **translations:** 500 on new translations endpoint TG-174 ([e7f06b1](https://github.com/tolgee/server/commit/e7f06b1d5bbe8787c21930e605b8d9022e689f2e))
* **translations:** Translation view > Fix Cursor with filters ([6ad95cb](https://github.com/tolgee/server/commit/6ad95cb3b230d7704fd7421cb188f14483dbe24d))
* **Translations:** fix missing filters ([9e3fc87](https://github.com/tolgee/server/commit/9e3fc87f5efacc5e6275ec3b9864a20f0e9c0008))
* **ual:** Fix translations loading for UAL (TG-152) ([837ed5b](https://github.com/tolgee/server/commit/837ed5bf3cea9d9ee3b13a9681ea7b683c2f20e4))
* **ual:** Fix translations loading for UAL (TG-152) - release without testing (hotfix) ([5d32ebd](https://github.com/tolgee/server/commit/5d32ebd88c144f8bc502c738f7ccabe43d8651ba))
* **ual:** Fix translations loading for UAL (TG-152) - release without testing (revert workflow & add translations) ([a35f49d](https://github.com/tolgee/server/commit/a35f49d3029cd7ac6f3e1871d3f099e5aa50147f))
* **UserSettings:** fix ([9480c6e](https://github.com/tolgee/server/commit/9480c6eb6d59be848ada04f104943592624848bd))
* Fix api key creation with lower permissions ([#417](https://github.com/tolgee/server/issues/417)) ([f2cbed6](https://github.com/tolgee/server/commit/f2cbed6284fb75ac758c1d04f3aff45c2a8fe44c))
* Github authentication ([f9ca943](https://github.com/tolgee/server/commit/f9ca9430eed7e55094e629e6eedb600b4a3f94f6))
* Github authentication ([e167e8c](https://github.com/tolgee/server/commit/e167e8c3d8e3b056e082c317da457f417e383ee3))
* Property name of UserAccount nullability ([db5cbad](https://github.com/tolgee/server/commit/db5cbadd425ff30b3754e7710cdb0a3a917947f2))
* Rename "repository" to "project" and "addressPart" to "slug"  ([884eeda](https://github.com/tolgee/server/commit/884eedaa5589c3168f4bf28f4ae957a3c64d28f6))
* Reset password -> missing translations ([b68f568](https://github.com/tolgee/server/commit/b68f568ba79cc20ead52c048cfb0e23d45da98db))
* Screenshot upload loading feedback ([#419](https://github.com/tolgee/server/issues/419)) ([a536805](https://github.com/tolgee/server/commit/a536805a4f5adee66118c1c02405bce3220364dd))
* Server & Webapp > Repository name > validation size 500 is too many ([#420](https://github.com/tolgee/server/issues/420)) ([6cbb1ec](https://github.com/tolgee/server/commit/6cbb1ecdc1348ed2b9a438a57beec1fa435ff71b))
* Set lang property in DOM TG-219 ([7154919](https://github.com/tolgee/server/commit/7154919b3d40f112b914f1bc3b1193034162edc2))
* TG-112 Email verification on change ([#421](https://github.com/tolgee/server/issues/421)) ([f05d84d](https://github.com/tolgee/server/commit/f05d84dd5d8b690dcca3f3d491b351746af67641))
* TG-114 Mode without authentication > API keys > Remove user menu ([69d5b9f](https://github.com/tolgee/server/commit/69d5b9f97fd4dbfed69617795fccff42f1e6f7aa))


### Features

* **backend:** Complex Key update TG-345 ([9c34b52](https://github.com/tolgee/server/commit/9c34b52dc4b7fd1849263408966493c9b7f1a57b))
* Add comment count to translation view TG-253 ([191d5f7](https://github.com/tolgee/server/commit/191d5f7e3468270b0a8568de5fe0373329e5a441))
* Add focus manipulation to context TG-297 ([374a3cd](https://github.com/tolgee/server/commit/374a3cd14124ddea60b1a417a43d25247a4b82da))
* add library testing configuration ([0a6b312](https://github.com/tolgee/server/commit/0a6b312c35710ed2d052ad585e89fd6961260e2c))
* add nice blur to shortcuts ([1eb4929](https://github.com/tolgee/server/commit/1eb4929f94fb355ea413786b1ae34b55910858dc))
* add overlay for limited height text TG-201 ([5471c20](https://github.com/tolgee/server/commit/5471c2042fb41eb011edb683afb6a83fdee7b001))
* Add popup with new key form TG-293 ([bc67118](https://github.com/tolgee/server/commit/bc67118b6d5270e36cfe0756a07c8d20e80c499d))
* Add view for single key editing TG-258 ([b8a2725](https://github.com/tolgee/server/commit/b8a2725ac689820335c49f36157607638c49b1e5))
* Add view for single key editing TG-258 ([ea245da](https://github.com/tolgee/server/commit/ea245da4ce7037fd9fdfcf65ca92a805c0e1824c))
* allow multiple selected tags TG-263 ([e4f0ea2](https://github.com/tolgee/server/commit/e4f0ea2b2edd24e04a3a7f6afd488533a97bb21b))
* Arrow button in Menu TG-303 ([209c24e](https://github.com/tolgee/server/commit/209c24e871c252d47ba8515a3da79cf8a0d48d85))
* cell cleanup shared elements TG-201 ([f374dea](https://github.com/tolgee/server/commit/f374dea52a9d87f8ddb394a3180c6000db8fcee0))
* Enable basic caching TG-247 ([ba8b07d](https://github.com/tolgee/server/commit/ba8b07d830878ff81785a04d1091755ef92731e1))
* Enable comment not existing translation TG-252 ([bc65237](https://github.com/tolgee/server/commit/bc652373e98c5bcbb64803134c070b977107f57d))
* Enable image pre-uploading TG-342 ([26c1d54](https://github.com/tolgee/server/commit/26c1d545548f6c96fe2eab32cb0455837f98e2e3))
* improve global layout TG-201 ([48e5da4](https://github.com/tolgee/server/commit/48e5da4ce5a370f006c30fe251a38af670595327))
* improve login page layout ([c40ef24](https://github.com/tolgee/server/commit/c40ef24cce7a3961a1e3bef897dd2701ddd46a67))
* improve tags UX TG-201 ([bc8147f](https://github.com/tolgee/server/commit/bc8147ff0d6fd29c73a6b6ab848b87a205bedee6))
* Investigate intermittent test TG-249 ([c4c3cda](https://github.com/tolgee/server/commit/c4c3cda930c8d7ac6fb40982895347a262490f24))
* optimize key cell TG-201 ([e61712e](https://github.com/tolgee/server/commit/e61712eadee5488f0459d8dab626b595a543f574))
* Optimize list view TG-201 ([3acac3b](https://github.com/tolgee/server/commit/3acac3b983419220f923211468899c75aadf977e))
* Optimize table view TG-201 ([c056089](https://github.com/tolgee/server/commit/c05608993212d590e7c92591958d1990cf71be8d))
* Organizations project view navigation TG-194 ([5b003a4](https://github.com/tolgee/server/commit/5b003a48f8248aba13c51ac8fc0888dfdc50fdc6))
* Project creation with integration guide TG-270 ([d97ef94](https://github.com/tolgee/server/commit/d97ef94889539e574caf816d28e94a44cf1fa760))
* Remove key structuring TG-333 ([fa881ba](https://github.com/tolgee/server/commit/fa881ba39b3ecbf6056e6e60a3eb83765a80c3cb))
* Return tags and translations from key creation endpoint TG-316 ([77d6e96](https://github.com/tolgee/server/commit/77d6e9611fdb19ed614c95eb9ad294eba3e71376))
* **backend:** create key creation endpoint with translations and tags TG-277 ([202cfe3](https://github.com/tolgee/server/commit/202cfe3cc43405e6e928510050b5b11579e049d0))
* **Editor:** add parser translations TG-203 ([2d67938](https://github.com/tolgee/server/commit/2d6793893518c71bef45cee38cacc11b89846e2b))
* **Editor:** cleanup parser ([a5739ae](https://github.com/tolgee/server/commit/a5739ae8dd7f447b86868e5e711a1d3d98fab3c0))
* **Editor:** fix autofocus and error highlight ([edfe711](https://github.com/tolgee/server/commit/edfe711ee3af210b7a1c393d17574d230ca1b3c7))
* **Editor:** switch to ACE editor ([b07fb52](https://github.com/tolgee/server/commit/b07fb52349c4349d9c761156edf2dbbaa4690bb3))
* **Editor:** use codemirror ([ea29001](https://github.com/tolgee/server/commit/ea29001f5d2cfec73d854e3d4956082241486d92))
* **filter:** By multiple language/state TG-242 ([2ce9a08](https://github.com/tolgee/server/commit/2ce9a0851bcc7740afbe02c8bce217ae5b8ebeb7))
* **Filters:** tags empty message ([f2c2397](https://github.com/tolgee/server/commit/f2c2397892a707e20dbc127e522852ef84be6dcf))
* Filter by tags TG-263 ([a0ada15](https://github.com/tolgee/server/commit/a0ada1574aeaefa3a4b9e5680e03cde97fa63a0e))
* Refactor loading - put it on top like github and use it globally TG-110 ([a0143ab](https://github.com/tolgee/server/commit/a0143ab03d91a68418d5d63f78d187e4e36578fe))
* Tag improvements TG-274 ([e5eb406](https://github.com/tolgee/server/commit/e5eb4067fc09a3bf4fd1c9840e64c15f5d1074f3))
* Thinner top bar TG-218 ([c7d073e](https://github.com/tolgee/server/commit/c7d073ebfc1723f411bef3b3c9220c8bcaeb2c05))
* Translations - comments TG-186 ([c7b06f5](https://github.com/tolgee/server/commit/c7b06f53dc2d1e0629193e97743d7777c78bf3e5))
* Translations - reflect query in url TG-259 ([18c3370](https://github.com/tolgee/server/commit/18c337080989b3811852d5aba5996aa50e89e895))
* Translations counter and UP button TG-269 ([c6b3719](https://github.com/tolgee/server/commit/c6b3719d36f145026a77d94a92a37d975f4cb202))
* **languages:** Language suggestion order TG-210 ([7148c91](https://github.com/tolgee/server/commit/7148c917df6e6399442a2ce9bae82a66287932ad))
* **languages:** Move languages out from project settings TG-212 ([8332185](https://github.com/tolgee/server/commit/8332185fd79b659fa1e34bec74a136fb79ca8bc5))
* **Loading:** fix global loading and language settings header ([267370b](https://github.com/tolgee/server/commit/267370bdf2780bd10cc6a49d63097dda03b9a1c7))
* **projects:** Projects list dashboard TG-185 ([ad99047](https://github.com/tolgee/server/commit/ad99047049116d499337cceabeac0596ee259a08))
* **projects:** Projects list dashboard TG-185 ([2e18c81](https://github.com/tolgee/server/commit/2e18c811bae9d41a7c05a5f0858aea23955d6763))
* **projects:** Projects list dashboard TG-185 ([e2ead96](https://github.com/tolgee/server/commit/e2ead9600e6fb94df4de68d072b362626b4af628))
* **projects:** Projects list dashboard TG-185 ([dc801ec](https://github.com/tolgee/server/commit/dc801ece7a89d680390af9e8b90875cbd0719f00))
* **projects:** Projects list dashboard TG-185 ([2953137](https://github.com/tolgee/server/commit/29531371891157a5ecdb5818c5fccaeb1febaecb))
* **projects:** Projects list dashboard TG-185 ([c8f34f6](https://github.com/tolgee/server/commit/c8f34f66cf89bc23d585c7d360102e8cbd6333c2))
* **projects:** Projects list dashboard TG-185 ([52b9a9b](https://github.com/tolgee/server/commit/52b9a9b48e656e67065255315797e1951e9ce102))
* **projects:** Projects list dashboard TG-185 ([4cd2098](https://github.com/tolgee/server/commit/4cd2098cd50a285e37d6aa808bc6cf43499b42e3))
* **projects:** Projects list dashboard TG-185 ([eee53e5](https://github.com/tolgee/server/commit/eee53e566a467b892015f12c03991fce797bd76d))
* **projects:** Projects list dashboard TG-193 ([14db9d9](https://github.com/tolgee/server/commit/14db9d9e45a701f1745e03ebd143be131f2ed289))
* **projects:** Projects list dashboard TG-193 ([d481c67](https://github.com/tolgee/server/commit/d481c67b5f4c64da6749952a680870816eff2032))
* **server:** Add option to leave project TG-220 ([cf58c4e](https://github.com/tolgee/server/commit/cf58c4e1eefd743c976d55ca596103e8a8aeb633))
* **tags:** Tags API TG-185 ([62e5fa1](https://github.com/tolgee/server/commit/62e5fa1948338e2b4812846539bd7b56d9abee4b))
* **Tags:** add autocomplete and tests TG-184 ([a91782f](https://github.com/tolgee/server/commit/a91782f24fd0323abba5ded39a9ca217662fd914))
* **Translation:** unify translation states with dashboard TG-182 ([fbdab61](https://github.com/tolgee/server/commit/fbdab610b60ee7e8ed38def6c4d6819dff9c6106))
* **translations:** Backend > Filter by state TG-231 ([d9a4f9c](https://github.com/tolgee/server/commit/d9a4f9c93c55e5419660ec788cfea6600eaeb2e1))
* **translations:** Restrict translation length to 2000 characters TG-126 ([0a5de35](https://github.com/tolgee/server/commit/0a5de35e697d4d11daa41b453db9daf942f15943))
* Filter by tag TG-240 ([dac9cd0](https://github.com/tolgee/server/commit/dac9cd055afcdad651efda4d6658861f13767a83))
* **api:** Translations API V2 & Refactoring ([62722cf](https://github.com/tolgee/server/commit/62722cf9d83ebf99a996990b463273ef2ba25bf6))
* **api:** Translations API V2 & Refactoring ([5ab31de](https://github.com/tolgee/server/commit/5ab31de3438dee69f36e5cc1e7097f5656a4c510))
* **api:** Translations API V2 & Refactoring ([993f557](https://github.com/tolgee/server/commit/993f5577ccfe4fc9c4358140869f511d0208f4f0))
* **api:** Translations API V2 & Refactoring ([a44e2da](https://github.com/tolgee/server/commit/a44e2da9ea0f8dde253cfac26545737f302c0890))
* **api:** Translations API V2 & Refactoring ([4fb461d](https://github.com/tolgee/server/commit/4fb461d82a23f6e1d4346bb8401dd303517bed19))
* **api:** Translations API V2 & Refactoring ([10ce3bb](https://github.com/tolgee/server/commit/10ce3bb509219c7e55f381304e888955ef0c65df))
* **api:** Translations API V2 & Refactoring ([0f2f19e](https://github.com/tolgee/server/commit/0f2f19e4ff455474ea860c8d3d19702cf3fcc622))
* **api:** Translations API V2 & Refactoring ([fffc0a3](https://github.com/tolgee/server/commit/fffc0a34cfa29a44c2cf7ed89e67f0e95722ccfb))
* **api:** Translations API V2 & Refactoring ([33ce9de](https://github.com/tolgee/server/commit/33ce9deadd495edfd7e463aaab86877cfb39f70b))
* **api:** Translations API V2 & Refactoring ([822a8e4](https://github.com/tolgee/server/commit/822a8e4170a7f559cf80bbe4bfdfda3312b5a00f))
* **api:** Translations API V2 & Refactoring ([12e40b6](https://github.com/tolgee/server/commit/12e40b6a7c8e00ef4aba6d57663adbf7a008e35e))
* **api:** Translations API V2 & Refactoring ([24aa15f](https://github.com/tolgee/server/commit/24aa15f8db87c3b93604f9da7ddd595bc6fdfb97))
* **api:** Translations API V2 & Refactoring ([1546078](https://github.com/tolgee/server/commit/1546078b9966d4c62b17caf3d0ef32110aa1bcfa))
* **api:** Translations API V2 & Refactoring ([be1ea5d](https://github.com/tolgee/server/commit/be1ea5d9d2f748b756f83bbecb4fb6af41d269d7))
* **api:** Translations API V2 & Refactoring - cursor ([e12d7b6](https://github.com/tolgee/server/commit/e12d7b67d51a76855c7c7fd75f2e4aa0e944b3e7))
* **api:** Translations API V2 & Refactoring - cursor creation ([9b7dc7f](https://github.com/tolgee/server/commit/9b7dc7f2dd0ea47eb383f493b2495ce98c739650))
* **api:** Translations API V2 & Refactoring - selected languages in model ([1a5c8c4](https://github.com/tolgee/server/commit/1a5c8c4f940ebdbeeed62561321c59d87afa351c))
* **api:** Translations API V2 & Refactoring ([#599](https://github.com/tolgee/server/issues/599)) ([44990a8](https://github.com/tolgee/server/commit/44990a83b90129c06efeedce76be20e765cfe106))
* **configuration:** fix eslint/prettier issues ([#593](https://github.com/tolgee/server/issues/593)) ([4fc3017](https://github.com/tolgee/server/commit/4fc30170ec4421717e3a920cefbc78c373f39141))
* **Editor:** add editor and better navigation ([8541928](https://github.com/tolgee/server/commit/8541928c3b1e87710166b9b9705c093c9c05e8f0))
* **eslint:** more strict rules ([#562](https://github.com/tolgee/server/issues/562)) ([c5d07f1](https://github.com/tolgee/server/commit/c5d07f10f5904781896d6484571fb1683977a282))
* **folders:** update folder structure and add aliases ([#598](https://github.com/tolgee/server/issues/598)) ([13dfb7e](https://github.com/tolgee/server/commit/13dfb7e4b3cba0117be7ce97d47fe7b22bf1d050))
* **InvitationLink:** fix code remembering and add tests ([#597](https://github.com/tolgee/server/issues/597)) ([e836f64](https://github.com/tolgee/server/commit/e836f64bca0bf7465200b6f56a6da362ae013b5e))
* more react query migration ([609739f](https://github.com/tolgee/server/commit/609739f9bce77454bf54e199dbdb6071d302d653))
* **CustomIcons:** fix fill color and use new translations icon ([#592](https://github.com/tolgee/server/issues/592)) ([73389ed](https://github.com/tolgee/server/commit/73389ed294f85ea204a0ca27809b931c1dbb183e))
* **languages:** TG-140 - New languages ([#580](https://github.com/tolgee/server/issues/580)) ([87f9eda](https://github.com/tolgee/server/commit/87f9eda0af55beb55c066c97261b852d6200f190)), closes [#558](https://github.com/tolgee/server/issues/558) [#561](https://github.com/tolgee/server/issues/561) [#551](https://github.com/tolgee/server/issues/551) [#550](https://github.com/tolgee/server/issues/550) [#547](https://github.com/tolgee/server/issues/547) [#560](https://github.com/tolgee/server/issues/560) [#553](https://github.com/tolgee/server/issues/553) [#544](https://github.com/tolgee/server/issues/544) [#571](https://github.com/tolgee/server/issues/571)
* **MenuIcons:** change to custom ([#584](https://github.com/tolgee/server/issues/584)) ([6985857](https://github.com/tolgee/server/commit/69858571b7aeb56591d29e5f73c47318b1985d1c))
* **Organizations:** use react query ([3184b4d](https://github.com/tolgee/server/commit/3184b4de104f27454e6761bd9986232772736f7e))
* **Projects:** use reactQuery consistently ([#585](https://github.com/tolgee/server/issues/585)) ([150f328](https://github.com/tolgee/server/commit/150f328e73da2b217a0bbc7e4f0a9892591ba883))
* **react-query:** use instead of redux ([e994bd4](https://github.com/tolgee/server/commit/e994bd409f844e5381407ed3b8ed1d43bf3cd27b))
* **ReactQuery:** refactor to universal fetching hook ([#589](https://github.com/tolgee/server/issues/589)) ([6283bed](https://github.com/tolgee/server/commit/6283bedcaed737231b7b3854ed5c14f3749ea48b))
* **sockets:** Enabled by default, add configuration property for frontend ([babf937](https://github.com/tolgee/server/commit/babf937b3ef99b240512dfa39a5ea046544ae886))
* **sockets:** Enabled by default, add configuration property for frontend ([95ba141](https://github.com/tolgee/server/commit/95ba141d70afdd3c4bdc2d7c7da9bfe11b2a10bc))
* **sockets:** Preview of socket-io feature ([a1addc8](https://github.com/tolgee/server/commit/a1addc85f032534b32f1a257e625a371dee43c6d))
* **sockets:** Socket.io preview ([9d2774e](https://github.com/tolgee/server/commit/9d2774e1ab986b91519fd391fdf560a936e82462))
* **sockets:** Socket.io preview ([7d3fb4e](https://github.com/tolgee/server/commit/7d3fb4eaa2d61722c579853b3dffd9f0b94e3206))
* **sockets:** Socket.io preview ([784ea91](https://github.com/tolgee/server/commit/784ea914f24cad643f0bb22bcbfa1210c5c84f7b))
* **sockets:** Socket.io preview ([1b19d98](https://github.com/tolgee/server/commit/1b19d98f629e17d22bd52c7d649c18e7d3224a9d))
* **sockets:** Socket.io preview ([7240fb6](https://github.com/tolgee/server/commit/7240fb6c8919bf5f6c36ae91a6ce12bd1c46f0ea))
* **sockets:** Socket.io preview ([7b719b1](https://github.com/tolgee/server/commit/7b719b18cf833c5db61174fc24bac6ac221fb3c2))
* **sockets:** Socket.io preview ([5c41937](https://github.com/tolgee/server/commit/5c41937f28a660750dc418f488a6056bb4ddfc5d))
* **Translations:** add delete button ([f7ce766](https://github.com/tolgee/server/commit/f7ce7665d57deb75de51e26900e33f5d922f008c))
* **Translations:** add filters ([8df3950](https://github.com/tolgee/server/commit/8df3950654cdd4fc25162dbcf4145767af967bae))
* **Translations:** add list view ([443d759](https://github.com/tolgee/server/commit/443d7594c3bf73bfec3112f19d65d33ac9caf943))
* **Translations:** add more tests ([d051f47](https://github.com/tolgee/server/commit/d051f4704196d729aa0eebbdf9adfafbd345f8fb))
* **Translations:** Add new key creation ([ad07e6e](https://github.com/tolgee/server/commit/ad07e6e951529c21c7af336072202cc76b64dcf4))
* **Translations:** add statuses TG-182 ([5cf4060](https://github.com/tolgee/server/commit/5cf4060d648680653d8b87dfdce3b7b8b2669ee9))
* **Translations:** add translation examples ([81a068d](https://github.com/tolgee/server/commit/81a068d1378daa1f1c6c4dd99fb51e23e38df4fc))
* **Translations:** fix empty data and refactor context ([7d3d063](https://github.com/tolgee/server/commit/7d3d063944116a24163c455ce4fc3f82b1b3d376))
* **Translations:** fix layout under 1000px TG-199 ([96922f7](https://github.com/tolgee/server/commit/96922f7d8144014943156f6f85bc8bc2d97b11b0))
* **Translations:** fix padding and margins ([84ad1ce](https://github.com/tolgee/server/commit/84ad1ce080a061c8c4ad289c6b21f3f6902fd2e9))
* **Translations:** fix selected languages localstorage bug ([7b95d11](https://github.com/tolgee/server/commit/7b95d119a2cbc41747c5eec79e522722d7a4e656))
* **Translations:** fix translations tests ([2c76216](https://github.com/tolgee/server/commit/2c76216e951ea4b7a653e9e429d354112ef4dbd2))
* **Translations:** fix useEditableRow ([22b77e3](https://github.com/tolgee/server/commit/22b77e338568ce0aa0dfce51405d649b0fbef708))
* **Translations:** gitignore and translation ([002569e](https://github.com/tolgee/server/commit/002569efc61bf2345dd621e670c317f366013f0d))
* **Translations:** improve design ([d62e018](https://github.com/tolgee/server/commit/d62e018ec8e23dd83ee609c1bcb1b3232e38f4e9))
* **Translations:** keep edit value on unmount and ask to discard ([5aa061d](https://github.com/tolgee/server/commit/5aa061d80a1e47a32ebde1d5d71e9e20d64f5a89))
* **Translations:** key creaction dialog ([25573b8](https://github.com/tolgee/server/commit/25573b81e5834b30cc75317fae011a1f6e65eae1))
* **Translations:** multiline translations and controls on bottom ([5cccc9a](https://github.com/tolgee/server/commit/5cccc9a850764f22873343af64d1e155a89a11dd))
* **Translations:** nice header ([edb3133](https://github.com/tolgee/server/commit/edb3133b606d65eb408fa705f3cc93c21e1cf383))
* **Translations:** prototype with context and basic functionality ([5793f50](https://github.com/tolgee/server/commit/5793f5076cb9561508e48fe82696f083fa812278))
* **Translations:** remove bottom loading ([3a2c5fe](https://github.com/tolgee/server/commit/3a2c5fe2125cd49e3c92e76db772ff250c4bec02))
* **Translations:** resizible columns ([ec223b3](https://github.com/tolgee/server/commit/ec223b34cdad5d64a3fd5e8394a1467d16e0af26))
* **Translations:** screenshots, selection and fix languages ([7fe34c3](https://github.com/tolgee/server/commit/7fe34c38cb032a6ff502281d74cfbfa6476fa835))
* **Translations:** scroll to active cell ([5cbb7a3](https://github.com/tolgee/server/commit/5cbb7a3fffebd771e9f385c02cab7a46ffbf69d5))
* **Translations:** sortable columns ([fdd148c](https://github.com/tolgee/server/commit/fdd148cd47cc1dda20c4137bb1ebce7903930fb1))
* **Translations:** switch to react-query ([#579](https://github.com/tolgee/server/issues/579)) ([f1d70ac](https://github.com/tolgee/server/commit/f1d70acd6f2a9f94786480926430aa96fe1000e4))
* **Translations:** table layout improve ([4726d77](https://github.com/tolgee/server/commit/4726d7750dddd9cc0a2694c5e12f367f36efae7a))
* **Translations:** text overflow fadeout ([73533b9](https://github.com/tolgee/server/commit/73533b9fc678229f3ecbc0c79e7dcc1a23a3d44b))
* **Translations:** update folder structure ([01fa4d2](https://github.com/tolgee/server/commit/01fa4d2b585e639dc98d7a0360889229992dfe6e))
* **Translations:** use cursor ([1334739](https://github.com/tolgee/server/commit/1334739b1936661677d9ada1f107b3ce069a824f))
* **Translations:** use plaintext for key editor ([e2d982d](https://github.com/tolgee/server/commit/e2d982d48c52d343c318bf10f03a42c3993f20ae))
* **Translations:** use virtualized list ([2770ce3](https://github.com/tolgee/server/commit/2770ce36c6e84f72f6b05bd0ca03c06b2feeb9c7))
* **ui:** Filters by translation state TG-234 ([98c5448](https://github.com/tolgee/server/commit/98c5448b8a1bf0cbe9f3bcb90e0b4706370f23d7))
* new import ([452e3d0](https://github.com/tolgee/server/commit/452e3d0e3f70eabea3410ba8f1b2093067854960)), closes [#423](https://github.com/tolgee/server/issues/423) [#425](https://github.com/tolgee/server/issues/425) [#422](https://github.com/tolgee/server/issues/422) [#431](https://github.com/tolgee/server/issues/431) [#430](https://github.com/tolgee/server/issues/430) [#429](https://github.com/tolgee/server/issues/429) [#427](https://github.com/tolgee/server/issues/427) [#432](https://github.com/tolgee/server/issues/432) [#433](https://github.com/tolgee/server/issues/433) [#437](https://github.com/tolgee/server/issues/437) [#436](https://github.com/tolgee/server/issues/436) [#443](https://github.com/tolgee/server/issues/443) [#442](https://github.com/tolgee/server/issues/442) [#441](https://github.com/tolgee/server/issues/441) [#438](https://github.com/tolgee/server/issues/438) [#439](https://github.com/tolgee/server/issues/439) [#440](https://github.com/tolgee/server/issues/440) [#532](https://github.com/tolgee/server/issues/532) [#531](https://github.com/tolgee/server/issues/531) [#530](https://github.com/tolgee/server/issues/530) [#528](https://github.com/tolgee/server/issues/528) [#525](https://github.com/tolgee/server/issues/525) [#523](https://github.com/tolgee/server/issues/523) [#522](https://github.com/tolgee/server/issues/522) [#521](https://github.com/tolgee/server/issues/521) [#520](https://github.com/tolgee/server/issues/520) [#515](https://github.com/tolgee/server/issues/515) [#509](https://github.com/tolgee/server/issues/509) [#506](https://github.com/tolgee/server/issues/506) [#517](https://github.com/tolgee/server/issues/517) [#501](https://github.com/tolgee/server/issues/501) [#494](https://github.com/tolgee/server/issues/494) [#491](https://github.com/tolgee/server/issues/491) [#464](https://github.com/tolgee/server/issues/464) [#519](https://github.com/tolgee/server/issues/519) [#496](https://github.com/tolgee/server/issues/496) [#463](https://github.com/tolgee/server/issues/463) [#513](https://github.com/tolgee/server/issues/513) [#492](https://github.com/tolgee/server/issues/492) [#478](https://github.com/tolgee/server/issues/478) [#476](https://github.com/tolgee/server/issues/476) [#450](https://github.com/tolgee/server/issues/450) [#456](https://github.com/tolgee/server/issues/456) [#518](https://github.com/tolgee/server/issues/518) [#460](https://github.com/tolgee/server/issues/460) [#455](https://github.com/tolgee/server/issues/455) [#462](https://github.com/tolgee/server/issues/462) [#511](https://github.com/tolgee/server/issues/511) [#510](https://github.com/tolgee/server/issues/510) [#511](https://github.com/tolgee/server/issues/511) [#510](https://github.com/tolgee/server/issues/510)

# [1.0.0-alpha.142](https://github.com/tolgee/server/compare/v1.0.0-alpha.141...v1.0.0-alpha.142) (2021-10-04)


### Features

* **backend:** Complex Key update TG-345 ([9c34b52](https://github.com/tolgee/server/commit/9c34b52dc4b7fd1849263408966493c9b7f1a57b))

# [1.0.0-alpha.141](https://github.com/tolgee/server/compare/v1.0.0-alpha.140...v1.0.0-alpha.141) (2021-10-04)


### Features

* add nice blur to shortcuts ([1eb4929](https://github.com/tolgee/server/commit/1eb4929f94fb355ea413786b1ae34b55910858dc))

# [1.0.0-alpha.140](https://github.com/tolgee/server/compare/v1.0.0-alpha.139...v1.0.0-alpha.140) (2021-10-01)


### Bug Fixes

* page disappearing when lazy loading ([71d60af](https://github.com/tolgee/server/commit/71d60af04c09af940a42a85886225ee0680c917e))

# [1.0.0-alpha.139](https://github.com/tolgee/server/compare/v1.0.0-alpha.138...v1.0.0-alpha.139) (2021-10-01)


### Bug Fixes

* Concept of the help for keyboard shortcuts TG-297 ([cf57858](https://github.com/tolgee/server/commit/cf578585d28beab2aacc32c1fc8d4435216c2c3c))
* Use Material Link component for links in Login view TG-328 ([2dfbf7e](https://github.com/tolgee/server/commit/2dfbf7edb52b9ced792d2dcd8037cc5d240609b6))


### Features

* Add focus manipulation to context TG-297 ([374a3cd](https://github.com/tolgee/server/commit/374a3cd14124ddea60b1a417a43d25247a4b82da))

# [1.0.0-alpha.138](https://github.com/tolgee/server/compare/v1.0.0-alpha.137...v1.0.0-alpha.138) (2021-10-01)


### Features

* Enable image pre-uploading TG-342 ([26c1d54](https://github.com/tolgee/server/commit/26c1d545548f6c96fe2eab32cb0455837f98e2e3))

# [1.0.0-alpha.137](https://github.com/tolgee/server/compare/v1.0.0-alpha.136...v1.0.0-alpha.137) (2021-09-30)


### Bug Fixes

* comments layout not working in safari fix ([b5c1977](https://github.com/tolgee/server/commit/b5c19774a67a56c58fc1a8abf954e7c7a34546d7))
* fit github button regardless the translation on button ([6d4d0c0](https://github.com/tolgee/server/commit/6d4d0c0ba7d06c5d8b1e6ef03cb39f62a39caef7))
* Hiding menu jumping TG-312 ([107fe1b](https://github.com/tolgee/server/commit/107fe1b43947b694f7ed56a4822714b841030c8a))
* Screenshot window aligning text TG-311 ([7449a06](https://github.com/tolgee/server/commit/7449a0640bcaab4914c0659970687ca83dbd63a9))
* translations multiline crop not working on menu collapse ([5b04011](https://github.com/tolgee/server/commit/5b04011bb688f0644ac9f494e5e949c055311273))


### Features

* Arrow button in Menu TG-303 ([209c24e](https://github.com/tolgee/server/commit/209c24e871c252d47ba8515a3da79cf8a0d48d85))
* Project creation with integration guide TG-270 ([d97ef94](https://github.com/tolgee/server/commit/d97ef94889539e574caf816d28e94a44cf1fa760))
* Remove key structuring TG-333 ([fa881ba](https://github.com/tolgee/server/commit/fa881ba39b3ecbf6056e6e60a3eb83765a80c3cb))

# [1.0.0-alpha.136](https://github.com/tolgee/server/compare/v1.0.0-alpha.135...v1.0.0-alpha.136) (2021-09-30)


### Bug Fixes

* comments layout not working in safari fix ([b5c1977](https://github.com/tolgee/server/commit/b5c19774a67a56c58fc1a8abf954e7c7a34546d7))
* Comments should be preformatted TG-299 ([2437e5a](https://github.com/tolgee/server/commit/2437e5a5391115c2df9b5159ad69a8960630be25))
* fit github button regardless the translation on button ([6d4d0c0](https://github.com/tolgee/server/commit/6d4d0c0ba7d06c5d8b1e6ef03cb39f62a39caef7))
* Hiding menu jumping TG-312 ([107fe1b](https://github.com/tolgee/server/commit/107fe1b43947b694f7ed56a4822714b841030c8a))
* Screenshot window aligning text TG-311 ([7449a06](https://github.com/tolgee/server/commit/7449a0640bcaab4914c0659970687ca83dbd63a9))
* translations multiline crop not working on menu collapse ([5b04011](https://github.com/tolgee/server/commit/5b04011bb688f0644ac9f494e5e949c055311273))


### Features

* Arrow button in Menu TG-303 ([209c24e](https://github.com/tolgee/server/commit/209c24e871c252d47ba8515a3da79cf8a0d48d85))
* improve login page layout ([c40ef24](https://github.com/tolgee/server/commit/c40ef24cce7a3961a1e3bef897dd2701ddd46a67))
* Project creation with integration guide TG-270 ([d97ef94](https://github.com/tolgee/server/commit/d97ef94889539e574caf816d28e94a44cf1fa760))

# [1.0.0-alpha.136](https://github.com/tolgee/server/compare/v1.0.0-alpha.135...v1.0.0-alpha.136) (2021-09-30)


### Bug Fixes

* comments layout not working in safari fix ([b5c1977](https://github.com/tolgee/server/commit/b5c19774a67a56c58fc1a8abf954e7c7a34546d7))
* Comments should be preformatted TG-299 ([2437e5a](https://github.com/tolgee/server/commit/2437e5a5391115c2df9b5159ad69a8960630be25))
* fit github button regardless the translation on button ([6d4d0c0](https://github.com/tolgee/server/commit/6d4d0c0ba7d06c5d8b1e6ef03cb39f62a39caef7))
* Hiding menu jumping TG-312 ([107fe1b](https://github.com/tolgee/server/commit/107fe1b43947b694f7ed56a4822714b841030c8a))
* Screenshot window aligning text TG-311 ([7449a06](https://github.com/tolgee/server/commit/7449a0640bcaab4914c0659970687ca83dbd63a9))
* translations multiline crop not working on menu collapse ([5b04011](https://github.com/tolgee/server/commit/5b04011bb688f0644ac9f494e5e949c055311273))


### Features

* improve login page layout ([c40ef24](https://github.com/tolgee/server/commit/c40ef24cce7a3961a1e3bef897dd2701ddd46a67))
* Project creation with integration guide TG-270 ([d97ef94](https://github.com/tolgee/server/commit/d97ef94889539e574caf816d28e94a44cf1fa760))

# [1.0.0-alpha.136](https://github.com/tolgee/server/compare/v1.0.0-alpha.135...v1.0.0-alpha.136) (2021-09-24)


### Bug Fixes

* comments layout not working in safari fix ([b5c1977](https://github.com/tolgee/server/commit/b5c19774a67a56c58fc1a8abf954e7c7a34546d7))
* Comments should be preformatted TG-299 ([2437e5a](https://github.com/tolgee/server/commit/2437e5a5391115c2df9b5159ad69a8960630be25))
* fit github button regardless the translation on button ([6d4d0c0](https://github.com/tolgee/server/commit/6d4d0c0ba7d06c5d8b1e6ef03cb39f62a39caef7))
* Hiding menu jumping TG-312 ([107fe1b](https://github.com/tolgee/server/commit/107fe1b43947b694f7ed56a4822714b841030c8a))
* Screenshot window aligning text TG-311 ([7449a06](https://github.com/tolgee/server/commit/7449a0640bcaab4914c0659970687ca83dbd63a9))
* translations multiline crop not working on menu collapse ([5b04011](https://github.com/tolgee/server/commit/5b04011bb688f0644ac9f494e5e949c055311273))


### Features

* improve login page layout ([c40ef24](https://github.com/tolgee/server/commit/c40ef24cce7a3961a1e3bef897dd2701ddd46a67))

# [1.0.0-alpha.136](https://github.com/tolgee/server/compare/v1.0.0-alpha.135...v1.0.0-alpha.136) (2021-09-23)


### Bug Fixes

* comments layout not working in safari fix ([b5c1977](https://github.com/tolgee/server/commit/b5c19774a67a56c58fc1a8abf954e7c7a34546d7))
* Comments should be preformatted TG-299 ([2437e5a](https://github.com/tolgee/server/commit/2437e5a5391115c2df9b5159ad69a8960630be25))
* Hiding menu jumping TG-312 ([107fe1b](https://github.com/tolgee/server/commit/107fe1b43947b694f7ed56a4822714b841030c8a))
* Screenshot window aligning text TG-311 ([7449a06](https://github.com/tolgee/server/commit/7449a0640bcaab4914c0659970687ca83dbd63a9))
* translations multiline crop not working on menu collapse ([5b04011](https://github.com/tolgee/server/commit/5b04011bb688f0644ac9f494e5e949c055311273))


### Features

* improve login page layout ([c40ef24](https://github.com/tolgee/server/commit/c40ef24cce7a3961a1e3bef897dd2701ddd46a67))

# [1.0.0-alpha.136](https://github.com/tolgee/server/compare/v1.0.0-alpha.135...v1.0.0-alpha.136) (2021-09-23)


### Bug Fixes

* Comments should be preformatted TG-299 ([2437e5a](https://github.com/tolgee/server/commit/2437e5a5391115c2df9b5159ad69a8960630be25))
* Hiding menu jumping TG-312 ([107fe1b](https://github.com/tolgee/server/commit/107fe1b43947b694f7ed56a4822714b841030c8a))
* Screenshot window aligning text TG-311 ([7449a06](https://github.com/tolgee/server/commit/7449a0640bcaab4914c0659970687ca83dbd63a9))
* translations multiline crop not working on menu collapse ([5b04011](https://github.com/tolgee/server/commit/5b04011bb688f0644ac9f494e5e949c055311273))


### Features

* improve login page layout ([c40ef24](https://github.com/tolgee/server/commit/c40ef24cce7a3961a1e3bef897dd2701ddd46a67))

# [1.0.0-alpha.136](https://github.com/tolgee/server/compare/v1.0.0-alpha.135...v1.0.0-alpha.136) (2021-09-23)


### Bug Fixes

* Comments should be preformatted TG-299 ([2437e5a](https://github.com/tolgee/server/commit/2437e5a5391115c2df9b5159ad69a8960630be25))
* Hiding menu jumping TG-312 ([107fe1b](https://github.com/tolgee/server/commit/107fe1b43947b694f7ed56a4822714b841030c8a))
* Screenshot window aligning text TG-311 ([7449a06](https://github.com/tolgee/server/commit/7449a0640bcaab4914c0659970687ca83dbd63a9))


### Features

* improve login page layout ([c40ef24](https://github.com/tolgee/server/commit/c40ef24cce7a3961a1e3bef897dd2701ddd46a67))

# [1.0.0-alpha.136](https://github.com/tolgee/server/compare/v1.0.0-alpha.135...v1.0.0-alpha.136) (2021-09-22)


### Bug Fixes

* Comments should be preformatted TG-299 ([2437e5a](https://github.com/tolgee/server/commit/2437e5a5391115c2df9b5159ad69a8960630be25))
* Hiding menu jumping TG-312 ([107fe1b](https://github.com/tolgee/server/commit/107fe1b43947b694f7ed56a4822714b841030c8a))


### Features

* improve login page layout ([c40ef24](https://github.com/tolgee/server/commit/c40ef24cce7a3961a1e3bef897dd2701ddd46a67))

# [1.0.0-alpha.135](https://github.com/tolgee/server/compare/v1.0.0-alpha.134...v1.0.0-alpha.135) (2021-09-21)


### Features

* add library testing configuration ([0a6b312](https://github.com/tolgee/server/commit/0a6b312c35710ed2d052ad585e89fd6961260e2c))
* Add popup with new key form TG-293 ([bc67118](https://github.com/tolgee/server/commit/bc67118b6d5270e36cfe0756a07c8d20e80c499d))

# [1.0.0-alpha.134](https://github.com/tolgee/server/compare/v1.0.0-alpha.133...v1.0.0-alpha.134) (2021-09-21)


### Features

* Return tags and translations from key creation endpoint TG-316 ([77d6e96](https://github.com/tolgee/server/commit/77d6e9611fdb19ed614c95eb9ad294eba3e71376))

# [1.0.0-alpha.133](https://github.com/tolgee/server/compare/v1.0.0-alpha.132...v1.0.0-alpha.133) (2021-09-16)


### Bug Fixes

* Comments UX updates TG-292 ([7a23778](https://github.com/tolgee/server/commit/7a23778d0fac8bbd50dc89e5aacfe18e78bd9d7c))
* **single key edit view:** URL is not changed after key edit TG-284 ([def4050](https://github.com/tolgee/server/commit/def4050ee566015094114225c695d327ccafc14e))
* Key count toolbar is visible when few keys TG-283 ([db42e13](https://github.com/tolgee/server/commit/db42e1372bdbe6d0efff8a2875994e50eb7a3d93))

# [1.0.0-alpha.132](https://github.com/tolgee/server/compare/v1.0.0-alpha.131...v1.0.0-alpha.132) (2021-09-16)


### Bug Fixes

* **server:** Update Tolgee Deps TG-290 ([137b47b](https://github.com/tolgee/server/commit/137b47b87976a88adec89deb8394029000442af9))

# [1.0.0-alpha.131](https://github.com/tolgee/server/compare/v1.0.0-alpha.130...v1.0.0-alpha.131) (2021-09-15)


### Bug Fixes

* Cursor is returning unrelevant results when searching and going to second page TG-287 ([015a906](https://github.com/tolgee/server/commit/015a9060f1eddfa6ca04b1ab060a2b9edb86911a))
* Fix intermittent tests TG-289 ([0da35a2](https://github.com/tolgee/server/commit/0da35a22b87eacbe0b9615bb4a208ea7082bff24))
* Fix state UNTRANSLATED TG-282 ([c689ef8](https://github.com/tolgee/server/commit/c689ef88741b6971c1165926ac1325cb2b7e520f))


### Features

* **Filters:** tags empty message ([f2c2397](https://github.com/tolgee/server/commit/f2c2397892a707e20dbc127e522852ef84be6dcf))

# [1.0.0-alpha.130](https://github.com/tolgee/server/compare/v1.0.0-alpha.129...v1.0.0-alpha.130) (2021-09-13)


### Features

* Add view for single key editing TG-258 ([b8a2725](https://github.com/tolgee/server/commit/b8a2725ac689820335c49f36157607638c49b1e5))
* Add view for single key editing TG-258 ([ea245da](https://github.com/tolgee/server/commit/ea245da4ce7037fd9fdfcf65ca92a805c0e1824c))

# [1.0.0-alpha.129](https://github.com/tolgee/server/compare/v1.0.0-alpha.128...v1.0.0-alpha.129) (2021-09-13)


### Features

* Translations counter and UP button TG-269 ([c6b3719](https://github.com/tolgee/server/commit/c6b3719d36f145026a77d94a92a37d975f4cb202))

# [1.0.0-alpha.128](https://github.com/tolgee/server/compare/v1.0.0-alpha.127...v1.0.0-alpha.128) (2021-09-10)


### Bug Fixes

* Fix tag creation & keyMeta exception TG-279 ([23220f9](https://github.com/tolgee/server/commit/23220f9b046948858682ed8573ca57a776f97fd9))
* **backend:** Fix translations view total count TG-278 ([b9b7be2](https://github.com/tolgee/server/commit/b9b7be262b09be5c1ade5c32a70f9e68bc93d010))

# [1.0.0-alpha.127](https://github.com/tolgee/server/compare/v1.0.0-alpha.126...v1.0.0-alpha.127) (2021-09-09)


### Features

* **backend:** create key creation endpoint with translations and tags TG-277 ([202cfe3](https://github.com/tolgee/server/commit/202cfe3cc43405e6e928510050b5b11579e049d0))

# [1.0.0-alpha.126](https://github.com/tolgee/server/compare/v1.0.0-alpha.125...v1.0.0-alpha.126) (2021-09-09)


### Bug Fixes

* Background of hovered translation TG-217 ([def92ea](https://github.com/tolgee/server/commit/def92ea93fd0164b9b054ba5ab88047e0f52e7d3))

# [1.0.0-alpha.125](https://github.com/tolgee/server/compare/v1.0.0-alpha.124...v1.0.0-alpha.125) (2021-09-08)


### Bug Fixes

* Disable spellcheck on key TG-273 ([a2ac781](https://github.com/tolgee/server/commit/a2ac781bdccbe7154504932a6b5192dfb4e68a8c))
* fix too many tags requests ([b37f082](https://github.com/tolgee/server/commit/b37f082b87a1e4e1109366a282be016b77d0f187))


### Features

* Tag improvements TG-274 ([e5eb406](https://github.com/tolgee/server/commit/e5eb4067fc09a3bf4fd1c9840e64c15f5d1074f3))

# [1.0.0-alpha.124](https://github.com/tolgee/server/compare/v1.0.0-alpha.123...v1.0.0-alpha.124) (2021-09-08)


### Features

* allow multiple selected tags TG-263 ([e4f0ea2](https://github.com/tolgee/server/commit/e4f0ea2b2edd24e04a3a7f6afd488533a97bb21b))
* Filter by tags TG-263 ([a0ada15](https://github.com/tolgee/server/commit/a0ada1574aeaefa3a4b9e5680e03cde97fa63a0e))

# [1.0.0-alpha.123](https://github.com/tolgee/server/compare/v1.0.0-alpha.122...v1.0.0-alpha.123) (2021-09-07)


### Bug Fixes

* Dashboard clickable everywhere TG-262 ([e9d95d3](https://github.com/tolgee/server/commit/e9d95d30b76a2a6762c93aae1785aee9e857c389))

# [1.0.0-alpha.122](https://github.com/tolgee/server/compare/v1.0.0-alpha.121...v1.0.0-alpha.122) (2021-09-07)


### Bug Fixes

* **backend:** filter by multiple tags TG-268 ([4f3b05f](https://github.com/tolgee/server/commit/4f3b05ffdd335e7d0b3ad334ebab294a04f1f94a))

# [1.0.0-alpha.121](https://github.com/tolgee/server/compare/v1.0.0-alpha.120...v1.0.0-alpha.121) (2021-09-06)


### Features

* Thinner top bar TG-218 ([c7d073e](https://github.com/tolgee/server/commit/c7d073ebfc1723f411bef3b3c9220c8bcaeb2c05))
* Translations - reflect query in url TG-259 ([18c3370](https://github.com/tolgee/server/commit/18c337080989b3811852d5aba5996aa50e89e895))

# [1.0.0-alpha.120](https://github.com/tolgee/server/compare/v1.0.0-alpha.119...v1.0.0-alpha.120) (2021-09-03)


### Bug Fixes

* **TranslationCell:** fix controls at the bottom of the cell ([016fea5](https://github.com/tolgee/server/commit/016fea5e4e50a392eca77eb003e04007d4e1ad0b))
* Server getKeyTranslations ignores translation with same text TG-208 ([91662a4](https://github.com/tolgee/server/commit/91662a478394dbfea6723ab9be9d05595331f507))


### Features

* **ui:** Filters by translation state TG-234 ([98c5448](https://github.com/tolgee/server/commit/98c5448b8a1bf0cbe9f3bcb90e0b4706370f23d7))
* Translations - comments TG-186 ([c7b06f5](https://github.com/tolgee/server/commit/c7b06f53dc2d1e0629193e97743d7777c78bf3e5))

# [1.0.0-alpha.119](https://github.com/tolgee/server/compare/v1.0.0-alpha.118...v1.0.0-alpha.119) (2021-08-26)


### Bug Fixes

* Fix comment bugs TG-255 ([2808f98](https://github.com/tolgee/server/commit/2808f98d2f28c109f942d6469654dca236e43068))

# [1.0.0-alpha.118](https://github.com/tolgee/server/compare/v1.0.0-alpha.117...v1.0.0-alpha.118) (2021-08-25)


### Features

* **server:** Add option to leave project TG-220 ([cf58c4e](https://github.com/tolgee/server/commit/cf58c4e1eefd743c976d55ca596103e8a8aeb633))
* Add comment count to translation view TG-253 ([191d5f7](https://github.com/tolgee/server/commit/191d5f7e3468270b0a8568de5fe0373329e5a441))
* Enable comment not existing translation TG-252 ([bc65237](https://github.com/tolgee/server/commit/bc652373e98c5bcbb64803134c070b977107f57d))
* Refactor loading - put it on top like github and use it globally TG-110 ([a0143ab](https://github.com/tolgee/server/commit/a0143ab03d91a68418d5d63f78d187e4e36578fe))

# [1.0.0-alpha.117](https://github.com/tolgee/server/compare/v1.0.0-alpha.116...v1.0.0-alpha.117) (2021-08-23)


### Bug Fixes

* translations filters test ([d34646d](https://github.com/tolgee/server/commit/d34646d43ed1e4dedb9fc02289b6b733dea5d1d0))

# [1.0.0-alpha.116](https://github.com/tolgee/server/compare/v1.0.0-alpha.115...v1.0.0-alpha.116) (2021-08-23)


### Bug Fixes

* fix tests TG-201 ([e009686](https://github.com/tolgee/server/commit/e009686b2368c07ca73fef020f9e6093033b5bbe))


### Features

* add overlay for limited height text TG-201 ([5471c20](https://github.com/tolgee/server/commit/5471c2042fb41eb011edb683afb6a83fdee7b001))
* cell cleanup shared elements TG-201 ([f374dea](https://github.com/tolgee/server/commit/f374dea52a9d87f8ddb394a3180c6000db8fcee0))
* improve global layout TG-201 ([48e5da4](https://github.com/tolgee/server/commit/48e5da4ce5a370f006c30fe251a38af670595327))
* improve tags UX TG-201 ([bc8147f](https://github.com/tolgee/server/commit/bc8147ff0d6fd29c73a6b6ab848b87a205bedee6))
* optimize key cell TG-201 ([e61712e](https://github.com/tolgee/server/commit/e61712eadee5488f0459d8dab626b595a543f574))
* Optimize list view TG-201 ([3acac3b](https://github.com/tolgee/server/commit/3acac3b983419220f923211468899c75aadf977e))
* Optimize table view TG-201 ([c056089](https://github.com/tolgee/server/commit/c05608993212d590e7c92591958d1990cf71be8d))

# [1.0.0-alpha.115](https://github.com/tolgee/server/compare/v1.0.0-alpha.114...v1.0.0-alpha.115) (2021-08-20)


### Features

* Investigate intermittent test TG-249 ([c4c3cda](https://github.com/tolgee/server/commit/c4c3cda930c8d7ac6fb40982895347a262490f24))

# [1.0.0-alpha.114](https://github.com/tolgee/server/compare/v1.0.0-alpha.113...v1.0.0-alpha.114) (2021-08-13)


### Bug Fixes

* Add registration captcha TG-31 ([2fd644f](https://github.com/tolgee/server/commit/2fd644f78c084b6db9ac99e1165a43aee959d4af))

# [1.0.0-alpha.113](https://github.com/tolgee/server/compare/v1.0.0-alpha.112...v1.0.0-alpha.113) (2021-08-12)


### Features

* Organizations project view navigation TG-194 ([5b003a4](https://github.com/tolgee/server/commit/5b003a48f8248aba13c51ac8fc0888dfdc50fdc6))

# [1.0.0-alpha.112](https://github.com/tolgee/server/compare/v1.0.0-alpha.111...v1.0.0-alpha.112) (2021-08-11)


### Features

* Enable basic caching TG-247 ([ba8b07d](https://github.com/tolgee/server/commit/ba8b07d830878ff81785a04d1091755ef92731e1))

# [1.0.0-alpha.111](https://github.com/tolgee/server/compare/v1.0.0-alpha.110...v1.0.0-alpha.111) (2021-08-11)


### Bug Fixes

* Fix tag creation in safari and firefox TG-248 ([9a2b3d7](https://github.com/tolgee/server/commit/9a2b3d7741026e170ec9ad1493a91cbedde4d156))


### Features

* **translations:** Restrict translation length to 2000 characters TG-126 ([0a5de35](https://github.com/tolgee/server/commit/0a5de35e697d4d11daa41b453db9daf942f15943))

# [1.0.0-alpha.110](https://github.com/tolgee/server/compare/v1.0.0-alpha.109...v1.0.0-alpha.110) (2021-08-11)


### Bug Fixes

* Background of base view TG-216 ([2784bef](https://github.com/tolgee/server/commit/2784bef91075f9cd2fe082b14e417c8de55994f2))
* Filter select text too long TG-222 ([ef919b4](https://github.com/tolgee/server/commit/ef919b4fbb09adb66baef3d7158a2c86b2ebdb75))

# [1.0.0-alpha.109](https://github.com/tolgee/server/compare/v1.0.0-alpha.108...v1.0.0-alpha.109) (2021-08-11)


### Bug Fixes

* Fix base form validation and loading TG-245 ([06fe534](https://github.com/tolgee/server/commit/06fe5349d0156e51dbd73af10eb1b4d96e77e2dd))

# [1.0.0-alpha.108](https://github.com/tolgee/server/compare/v1.0.0-alpha.107...v1.0.0-alpha.108) (2021-08-11)


### Features

* **Tags:** add autocomplete and tests TG-184 ([a91782f](https://github.com/tolgee/server/commit/a91782f24fd0323abba5ded39a9ca217662fd914))

# [1.0.0-alpha.107](https://github.com/tolgee/server/compare/v1.0.0-alpha.106...v1.0.0-alpha.107) (2021-08-10)


### Bug Fixes

* Add version to the banner and UI TG-237 ([c5f8452](https://github.com/tolgee/server/commit/c5f8452dfe81d5de0f19c6896faaca2178ac243c))
* Fix universal flag TG-211 ([a09903a](https://github.com/tolgee/server/commit/a09903a7b55f5d0b7c28b46eb5bceffbbef77ba9))

# [1.0.0-alpha.106](https://github.com/tolgee/server/compare/v1.0.0-alpha.105...v1.0.0-alpha.106) (2021-08-09)


### Bug Fixes

* Fix project creation language validation TG-244 ([7bdd00e](https://github.com/tolgee/server/commit/7bdd00e27e50491c18d3a5c9a31118fc3b054c22))

# [1.0.0-alpha.105](https://github.com/tolgee/server/compare/v1.0.0-alpha.104...v1.0.0-alpha.105) (2021-08-09)


### Bug Fixes

* Fix dashboard legend percent counter TG-238 ([d60bc0b](https://github.com/tolgee/server/commit/d60bc0b887156af30b983dc451bcbef297cda4f5))


### Features

* **filter:** By multiple language/state TG-242 ([2ce9a08](https://github.com/tolgee/server/commit/2ce9a0851bcc7740afbe02c8bce217ae5b8ebeb7))

# [1.0.0-alpha.104](https://github.com/tolgee/server/compare/v1.0.0-alpha.103...v1.0.0-alpha.104) (2021-08-09)


### Bug Fixes

* Set lang property in DOM TG-219 ([7154919](https://github.com/tolgee/server/commit/7154919b3d40f112b914f1bc3b1193034162edc2))
* **filter:** Fix filter by state TG-239 ([adae02a](https://github.com/tolgee/server/commit/adae02ac7cb304bcceac278bebd57ba11d1f3e9c))


### Features

* Filter by tag TG-240 ([dac9cd0](https://github.com/tolgee/server/commit/dac9cd055afcdad651efda4d6658861f13767a83))

# [1.0.0-alpha.103](https://github.com/tolgee/server/compare/v1.0.0-alpha.102...v1.0.0-alpha.103) (2021-08-08)


### Bug Fixes

* **Socket:** add language to translation events TG-230 ([034f923](https://github.com/tolgee/server/commit/034f923e0deba945128924defd76d0f8ee093d8a))

# [1.0.0-alpha.102](https://github.com/tolgee/server/compare/v1.0.0-alpha.101...v1.0.0-alpha.102) (2021-08-05)


### Bug Fixes

* **import:** Let import expire in 2 hours TG-127 ([db1ad63](https://github.com/tolgee/server/commit/db1ad63e969e572a892d3cc82e1256949c02518c))
* **logo:** Update Tolgee Logo TG-225 ([cf42cb6](https://github.com/tolgee/server/commit/cf42cb633894d4254a8caffd8d8ee88182072ec1))

# [1.0.0-alpha.101](https://github.com/tolgee/server/compare/v1.0.0-alpha.100...v1.0.0-alpha.101) (2021-08-04)


### Features

* **languages:** Move languages out from project settings TG-212 ([8332185](https://github.com/tolgee/server/commit/8332185fd79b659fa1e34bec74a136fb79ca8bc5))

# [1.0.0-alpha.100](https://github.com/tolgee/server/compare/v1.0.0-alpha.99...v1.0.0-alpha.100) (2021-08-03)


### Bug Fixes

* **i18n:** Fix tests after i18n review TG-233 ([cbe66f0](https://github.com/tolgee/server/commit/cbe66f0694efe617efffacbb49a68032cc2d75c6))


### Features

* **languages:** Language suggestion order TG-210 ([7148c91](https://github.com/tolgee/server/commit/7148c917df6e6399442a2ce9bae82a66287932ad))
* **translations:** Backend > Filter by state TG-231 ([d9a4f9c](https://github.com/tolgee/server/commit/d9a4f9c93c55e5419660ec788cfea6600eaeb2e1))

# [1.0.0-alpha.99](https://github.com/tolgee/server/compare/v1.0.0-alpha.98...v1.0.0-alpha.99) (2021-08-03)


### Bug Fixes

* Show more fraction digits in project list legend TG-221 ([1e651ff](https://github.com/tolgee/server/commit/1e651fff8ff60c6d1d4dd518436b03b54a909f4c))

# [1.0.0-alpha.98](https://github.com/tolgee/server/compare/v1.0.0-alpha.97...v1.0.0-alpha.98) (2021-07-31)


### Features

* **Translations:** Add new key creation ([ad07e6e](https://github.com/tolgee/server/commit/ad07e6e951529c21c7af336072202cc76b64dcf4))

# [1.0.0-alpha.97](https://github.com/tolgee/server/compare/v1.0.0-alpha.96...v1.0.0-alpha.97) (2021-07-31)


### Features

* **projects:** Projects list dashboard TG-193 ([14db9d9](https://github.com/tolgee/server/commit/14db9d9e45a701f1745e03ebd143be131f2ed289))
