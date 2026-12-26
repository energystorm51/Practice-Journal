# Changelog

All notable changes to 功课本 are recorded here. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the app uses [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.3.0] - 2026-12-27

### Added

- Add the 许愿 tab ([b39483b](https://github.com/energystorm51/practice-journal/commit/b39483b28ca13a76052fcabb0af62b9331e73e89))
- Make a vow, with an estimate before you commit ([c3fa917](https://github.com/energystorm51/practice-journal/commit/c3fa917a0573c57e4bc21e6feeb1c0b85c69432f))
- Carry over a vow's earlier records as 已完成 ([cf8525b](https://github.com/energystorm51/practice-journal/commit/cf8525b7bfe75ed2382724a777ceca40bc2053a8))
- Make a vow with no end date, which just records until its total ([7998d71](https://github.com/energystorm51/practice-journal/commit/7998d715aded327eb98980dc8fb76fb91d14695c))
- Give a vow with no end date an optional amount per period ([56f2a3d](https://github.com/energystorm51/practice-journal/commit/56f2a3da9e76492cb27c5cb89c96695d1acdfef8))
- Estimate when a vow with no end date will be complete ([2f914c0](https://github.com/energystorm51/practice-journal/commit/2f914c0e12570bf8a3e1fa1f7a64f1ab74bd43f6))
- Let a vow with no end date go without a check-in period ([12a70bb](https://github.com/energystorm51/practice-journal/commit/12a70bb94b11f1c2dae6d932992c82d329a61a28))
- Add 每年 as a vow check-in period ([71524f9](https://github.com/energystorm51/practice-journal/commit/71524f974a2a91a421a6ae4911c824c2ba3dde97))
- Add 忏悔 for vows, and drop 度人 ([8de76c2](https://github.com/energystorm51/practice-journal/commit/8de76c2160127ac8816adc965d8188f64965621d))
- Add 其他 (counted in 次) for goals and vows ([8492bf0](https://github.com/energystorm51/practice-journal/commit/8492bf0a7a311d369c8db300d2a07d86a1016dc1))
- Mark required vow fields, and start without a deadline ([bfebabb](https://github.com/energystorm51/practice-journal/commit/bfebabbbcbbe7895ad3c65a2253f962aa00c63a3))
- Close the vow sheet only with ⊗ or Back, asking before dropping edits ([3cc6f7d](https://github.com/energystorm51/practice-journal/commit/3cc6f7d97e12199e0166cb99456c9d40707fb23e))
- See every period of a vow, and change or close it ([e5525c8](https://github.com/energystorm51/practice-journal/commit/e5525c8c96abe42c9905250886378a9bc7c4510d))
- Page through a vow's periods ([2037627](https://github.com/energystorm51/practice-journal/commit/2037627d78db396272840a08499183bc71dd98fd))
- Change a vow's type or start date ([e6bf6ff](https://github.com/energystorm51/practice-journal/commit/e6bf6ffeae96a636557ff681623612ec7d6d6ffe))
- Let 修改 change a vow's check-in period and deadline ([ba20472](https://github.com/energystorm51/practice-journal/commit/ba20472614e599e404bb1f168bfd936b77c694dd))
- Delete a vow and everything recorded for it ([408d7dc](https://github.com/energystorm51/practice-journal/commit/408d7dc9a423f61d8bd4e8323c798251db89e71e))
- Ask to extend or close a vow when its date passes ([2869a5b](https://github.com/energystorm51/practice-journal/commit/2869a5b585cdff8dfc15b317c9ba0a951205775a))
- Drag vows into your own order, and see finished ones ([5983909](https://github.com/energystorm51/practice-journal/commit/5983909a9894c8c6e390cf24a3dd69985b127ba4))
- Group vows by type on the 许愿 page ([e2c2c60](https://github.com/energystorm51/practice-journal/commit/e2c2c60409b7fd8d533db5d79cb1f17cb40e9d3c))
- Show vows on the day screen ([dbf5913](https://github.com/energystorm51/practice-journal/commit/dbf5913b1d626cec03b57704109144ade15548a4))
- Show vows in their type's group on the day screen ([002985a](https://github.com/energystorm51/practice-journal/commit/002985aae7c7bd7f2a4eccedded1a4f9d71c565d))
- Light up a day when every vow is kept too ([0c1f5fd](https://github.com/energystorm51/practice-journal/commit/0c1f5fd6722c3db5e705c24d0cead3d87750dc86))
- Show rays on the calendar for days every vow was kept ([f750c9c](https://github.com/energystorm51/practice-journal/commit/f750c9ce412b8c03f757f6ff14aea1f0d1117f3b))

### Fixed

- Play the sparkle and the rays once, not again on rotation or a return to the day ([ea72c6c](https://github.com/energystorm51/practice-journal/commit/ea72c6ca5c60511c89b513c4267c67eb1bb46814))

## [0.2.2] - 2026-12-22

### Changed

- Show the pink lotus as the app icon ([fd8bf49](https://github.com/energystorm51/practice-journal/commit/fd8bf49395b4117434878b025fcb00ccfa76092b))
- Add a ✓ beside undo to save a double-tapped count ([2a7dfbe](https://github.com/energystorm51/practice-journal/commit/2a7dfbeff8331636e04028eaadc6d562ac110227))
- Reset a goal to 0 when it's unticked, without asking how many ([ffee17b](https://github.com/energystorm51/practice-journal/commit/ffee17bbc9ed3983df1ab32edec811c4a7b9806e))

### Fixed

- Stop a later unsaved-change banner from jumping to a tab tapped earlier ([ae54210](https://github.com/energystorm51/practice-journal/commit/ae54210ac978f05349dc17e293723fb938ea45aa))

## [0.2.1] - 2026-12-19

### Added

- Add a gold lotus app icon, with a themed-icon layer ([e4aed43](https://github.com/energystorm51/practice-journal/commit/e4aed43f57abeb589b555f3375a8df96d5303184))
- Double-tap a count on the day screen to edit just that one ([de20d5a](https://github.com/energystorm51/practice-journal/commit/de20d5ad00f9f825477e6ceb0eddf5546470e152))

### Changed

- Apply a goal edit from tomorrow once today's target is met, and keep old names on past days ([9c23c23](https://github.com/energystorm51/practice-journal/commit/9c23c234e66c1f24a1e64085837dfa1c331b72d1))

## [0.2.0] - 2026-12-15

### Added

- Reorder goals by dragging in 功课 ([42b24ff](https://github.com/energystorm51/practice-journal/commit/42b24ff31a897b9e5f7e1a8e3c66d4d5eb64cc16))
- Choose light, dark or the phone's setting in 设置 ([f7b772d](https://github.com/energystorm51/practice-journal/commit/f7b772dbf399ae79c021c49e2fa413168e949511))
- Set the reminder time and interval in 设置 ([af58530](https://github.com/energystorm51/practice-journal/commit/af5853051fb5823087d4089108729a0086ec3040))
- Remind until the day is complete ([72efdd3](https://github.com/energystorm51/practice-journal/commit/72efdd35a3793dba8fa2d830f20cd8f3949b2667))
- Set the reminder again after a restart, an update or a time change ([55d5425](https://github.com/energystorm51/practice-journal/commit/55d5425551bfb7147ed4645b6b9ee9b72e63f59d))
- Move to the new date when the phone's time changes ([75dd176](https://github.com/energystorm51/practice-journal/commit/75dd176a02ea7e09f33050ab873e38941400eb50))
- Show when notifications are off, with shortcuts to fix it ([ce4ae36](https://github.com/energystorm51/practice-journal/commit/ce4ae36efa0270e0ac674be5f779423146bfa755))
- Guide reminders through the first run ([64f0d2f](https://github.com/energystorm51/practice-journal/commit/64f0d2ffd154c77197afadb2f3c37a2891819ff1))
- Celebrate finishing the day with a gold sparkle ([e840b9c](https://github.com/energystorm51/practice-journal/commit/e840b9c72f0a2b5245ae45608bd58bd83e4c097d))

### Changed

- Draw the lotus as an even fan of two-tone petals ([befc087](https://github.com/energystorm51/practice-journal/commit/befc08789321e8dc2f937fc29da19f1ef6be76fc))
- Show a gold lotus on the day screen ([8af489d](https://github.com/energystorm51/practice-journal/commit/8af489d8f6a4c15c281886b5c13148792410a89d))

## [0.1.2] - 2026-12-14

### Changed

- Change counts only in an edit mode ([bbfe345](https://github.com/energystorm51/practice-journal/commit/bbfe34503a5c8e6e6bc8c0614d084d35fdc78de9))
- Use the compact count box in the untick dialog ([72fb638](https://github.com/energystorm51/practice-journal/commit/72fb63837d1c31ab10d735a7999589e86952967c))

## [0.1.1] - 2026-12-13

### Fixed

- Make the calendar's date cells square ([3c08641](https://github.com/energystorm51/practice-journal/commit/3c086418c3b4bd162161483e58868825a1a20fa3))
- Add a way back to the month from a day ([3e5060c](https://github.com/energystorm51/practice-journal/commit/3e5060ccc2e5e2ca7f17b2ed6d53545aa552475b))
- Shrink the number box and let go of it on tap or Done ([8b7c3e5](https://github.com/energystorm51/practice-journal/commit/8b7c3e5d2c352f599445b6f2f3b9fc7e664a6c65))

## [0.1.0] - 2026-12-13

### Added

- Add, edit and delete goals in 功课 ([0ab5b13](https://github.com/energystorm51/practice-journal/commit/0ab5b139ae8313307f039644f1a3fa2bfe136362))
- Record each goal's count on the day screen ([1b1d8e4](https://github.com/energystorm51/practice-journal/commit/1b1d8e4210238798f65e463f50b80203e80d1fed))
- Replace the whole count when typing in the number box ([7e61b56](https://github.com/energystorm51/practice-journal/commit/7e61b5677739d7164d72b5bc7230e93052a27ea6))
- Draw the lotus in the theme's colours ([aaa5d97](https://github.com/energystorm51/practice-journal/commit/aaa5d97f46faffc05768009addf00b2f1971c520))
- Show the month in 日历 ([caf85ce](https://github.com/energystorm51/practice-journal/commit/caf85ce4479d85c114e417e8abf923cc4cc5ac93))

## [0.0.1] - 2026-12-12

### Added

- Set up the Gradle build with an empty app ([c5eb7fd](https://github.com/energystorm51/practice-journal/commit/c5eb7fda7a090b0996945742d839bc0a17d424ff))
- Open the app in the 暖金 theme ([cdf98d9](https://github.com/energystorm51/practice-journal/commit/cdf98d9845afe7464772eab4a1d8daaedc76a9cc))
- Add the four bottom tabs ([1c073a8](https://github.com/energystorm51/practice-journal/commit/1c073a8468d2e88695f2cf2e66db031453a83cb5))
- Keep the selected tab label out of gold ([1324d06](https://github.com/energystorm51/practice-journal/commit/1324d066e1a3a2b8311237346ff70034a79044be))
