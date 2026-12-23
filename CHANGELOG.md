# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Security

- Active jobs are only listed on the console page for users with the scheduled-job permission.

### Changed

- The console page answers with a "no access" page (`403`) for users that are in neither the script execution nor the
  scheduled jobs allowed groups. Previously they got a console in which every action was refused.

## [19.2.2] - 2026-12-23

### Security

- Enforce the console permission on the audit, download, save and services endpoints and the scheduled-job permission on
  listing jobs. Previously these endpoints could be used without it, exposing other users' audit records
  [#110](https://github.com/orbinson/aem-groovy-console/pull/110).
- Audit records of scheduled jobs are only visible with the scheduled-job permission, also when `auditDisplayAll` is
  enabled, and record lookups can no longer escape the owner's audit folder [#110](https://github.com/orbinson/aem-groovy-console/pull/110).
- `auditDisplayAll` only widens reading: users can delete their own audit records (and scheduled-job records with the
  scheduled-job permission), and "Delete All" only clears the caller's own records.

### Changed

- Requesting, downloading or deleting an audit record that does not exist or is not accessible now returns `404`.

## [19.2.1] - 2026-11-20

### Fixed

- Keep `getPage` available when Sling Content Distribution is not installed by registering `distribute` and
  `invalidate` from a separate extension [#106](https://github.com/orbinson/aem-groovy-console/issues/106).

## [19.2.0] - 2026-09-03

### Changed

- Upgrade ASM from 9.7 to 9.10.1 so the console runs on Java 25 [#81](https://github.com/orbinson/aem-groovy-console/issues/81). ASM 9.7 rejects class files with major version 69 (`Unsupported class file major version 69`), which breaks SpiFly's weaving hook as soon as any bundle on the platform is compiled for Java 25.

### Added

- Java 25 to the CI build matrix

### Fixed

- `AuditRecord.getPath()`/`getResponse()` are now explicit non-final getters. Groovy generates a `final` accessor for a `final` field, and this toolchain has been observed to flip that across otherwise identical rebuilds, which `bnd-baseline` reports as a MAJOR break against the released 19.1.0 artifact. `be.orbinson.aem.groovy.console.audit` moves to 19.1.1 for the (non-breaking) loss of the `@Generated` marker on those two methods.
- Integration tests now launch a single aggregated Sling feature — the `all` package is converted up front with `sling-feature-converter-maven-plugin` instead of being installed as a content package after startup — and wait for the console servlet itself to answer rather than for a health check tag. The old setup let the health check go green while the install cascade was still refreshing bundles, so the tests raced it and got 404/409 from Sling's default POST servlet; CI on `19.x` had been failing this way since July. Ported from the 19.3.0 line.
- New `run` profile for a manual IT instance on a fixed port: `mvn clean install && mvn verify -Prun -pl it.tests`.
- The integration test port is now reserved from 8100-8999 instead of the OS ephemeral range, where a reserved port could be handed to a transient connection before Jetty bound it (`Failed to bind to 0.0.0.0:<port>` — a frequent local flake on macOS).

## [19.1.0] - 2026-05-04

### Changed

- Upgrade Groovy from 4.0.22 to 4.0.31

### Added

- Workaround for [SLING-13123](https://issues.apache.org/jira/browse/SLING-13123): Groovy bundles became fragments in 4.0.23+, but the Sling installer's `RestartActiveBundlesTask` would still try to restart them and fail. New `GroovyBundleToFragmentFixer` removes the fragments from that task. No-op when the Sling installer is not present (e.g. AEMaaCS) or when installer-core ≥ 3.14.6 is detected.
- IT coverage for fragment-contributed extension methods (`Date.format`, `groovy.json.*`, `groovy.xml.*`)

### Fixed

- `groovy-osgi` activator now correctly registers extension modules contributed by fragment bundles (e.g. `groovy-dateutil`, `groovy-json`, `groovy-xml`). Without this, `Date.format(String, TimeZone)` and similar fragment-contributed extension methods threw `MissingMethodException` at runtime. The activator walks to the host bundle's classloader for fragments and refreshes any modules pre-registered by Groovy's own scanner with a stale classloader.
- Move `maven-gpg-plugin` to the `release` profile so local builds don't require a GPG key
- Bump `aemanalyser-maven-plugin` from 1.5.8 to 1.6.18 (was emitting an outdated-version warning)

## [19.0.9] - 2026-05-03

### Added

- Integration tests using the Sling feature model launcher [#67](https://github.com/orbinson/aem-groovy-console/pull/67)
- Documentation for AEMaaCS Publish/Preview write operations [#72](https://github.com/orbinson/aem-groovy-console/issues/72)
- Documentation of binding variables and methods [#46](https://github.com/orbinson/aem-groovy-console/issues/46)

### Changed

- Upgrade integration test instance to Sling Starter 14 and use the all content package instead of a custom feature model

### Fixed

- Installation failure on AEMaaCS due to missing `/conf/groovyconsole` parent node [#74](https://github.com/orbinson/aem-groovy-console/issues/74)

## [19.0.8] - 2024-09-16

### Changed

- Update to version of ASM that supports JDK21 [#65](https://github.com/orbinson/aem-groovy-console/issues/65)

## [19.0.7] - 2024-08-07

### Changed

- Updated to latest groovy version [#53](https://github.com/orbinson/aem-groovy-console/issues/53)

## [19.0.6] - 2024-08-07

### Added

- Add Groovy console to the Tools menu [#56](https://github.com/orbinson/aem-groovy-console/issues/56)

### Changed

- Remove all dependencies on Guava [#62](https://github.com/orbinson/aem-groovy-console/issues/62)
- Fix Cloud pipeline package Overlap Issue [#52](https://github.com/orbinson/aem-groovy-console/issues/52)

## [19.0.5] - 2024-02-10

### Changed

- Create /var/groovyconsole/audit as sling:Folder to make type conflicts: [#50](https://github.com/orbinson/aem-groovy-console/issues/50)

## [19.0.4] - 2023-08-14

### Added

- Add distribute method using Sling Content Distribution: [#39](https://github.com/orbinson/aem-groovy-console/issues/39)

### Fixed

- Only insert service when searching after pressing <kbd>enter</kbd> when using arrow keys: [#43](https://github.com/orbinson/aem-groovy-console/issues/43)

## [19.0.3] - 2023-02-21

### Fixed

- Table component did not work anymore as expected  [#41](https://github.com/orbinson/aem-groovy-console/issues/41)

## [19.0.2] - 2023-02-21

### Fixed

- Table component did not work anymore as expected  [#41](https://github.com/orbinson/aem-groovy-console/issues/41)

## [19.0.1] - 2023-02-17

### Changed

- Compile with JDK 8 as to support AEM 6.5 customers who haven't updated yet

## [19.0.0] - 2023-02-15

### Changed

- Add invalidate method, replace current invalidate with name delete: [#37](https://github.com/orbinson/aem-groovy-console/pull/37)

## [18.0.3] - 2023-01-05

### Changed

- Only internal changes to automate releases

## [18.0.2] - 2023-01-05

### Changed

- Split the bundle into an API and Core bundle and add package versions: [#31](https://github.com/orbinson/aem-groovy-console/issues/31)
- Use the bnd-baseline-maven-plugin to verify when to upgrade the package versions: [#31](https://github.com/orbinson/aem-groovy-console/issues/31)

## [18.0.1] - 2023-01-04

### Changed

- Allow to select scripts in any directory: [#29](https://github.com/orbinson/aem-groovy-console/issues/29)

### Fixed

- Publish java docs to github pages: [#19](https://github.com/orbinson/aem-groovy-console/issues/19)
- Add MetaClassExtensions extensions: [#32](https://github.com/orbinson/aem-groovy-console/issues/32)

## [18.0.0] - 2022-01-30

### Added

- Merged [aem-groovy-extension](https://github.com/icfnext/aem-groovy-extension) into this project: [#10](https://github.com/orbinson/aem-groovy-console/pull/10)
- Execute scripts on all publish instances from author environment: [#1](https://github.com/orbinson/aem-groovy-console/pull/1)
- Add xpathQuery helper method: [#1](https://github.com/orbinson/aem-groovy-console/pull/1)
- Add sql2Query helper method: [#24](https://github.com/orbinson/aem-groovy-console/pull/24)

### Changed

- Enhance project structure for cloud readiness: [#1](https://github.com/orbinson/aem-groovy-console/pull/1)
- Minimum supported version AEM 6.5.10: [#11](https://github.com/orbinson/aem-groovy-console/pull/11)
- Update documentation links: [#18](https://github.com/orbinson/aem-groovy-console/pull/18)

### Fixed

- Fix datatables error dialog: [#9](https://github.com/orbinson/aem-groovy-console/pull/9)
- Service user mapping is created automatically for bundle: [#1](https://github.com/orbinson/aem-groovy-console/pull/1)

## [17.0.0] - 2021-01-12

- Last version released by [CID15](https://github.com/CID15/aem-groovy-console)

[unreleased]: https://github.com/orbinson/aem-groovy-console/compare/19.2.2...HEAD
[19.2.2]: https://github.com/orbinson/aem-groovy-console/compare/19.2.1...19.2.2
[19.2.1]: https://github.com/orbinson/aem-groovy-console/compare/19.2.0...19.2.1
[19.2.0]: https://github.com/orbinson/aem-groovy-console/compare/19.1.0...19.2.0
[19.1.0]: https://github.com/orbinson/aem-groovy-console/compare/19.0.9...19.1.0
[19.0.9]: https://github.com/orbinson/aem-groovy-console/compare/19.0.8...19.0.9
[19.0.8]: https://github.com/orbinson/aem-groovy-console/compare/19.0.7...19.0.8
[19.0.7]: https://github.com/orbinson/aem-groovy-console/compare/19.0.6...19.0.7
[19.0.6]: https://github.com/orbinson/aem-groovy-console/compare/19.0.5...19.0.6
[19.0.5]: https://github.com/orbinson/aem-groovy-console/compare/19.0.4...19.0.5
[19.0.4]: https://github.com/orbinson/aem-groovy-console/compare/19.0.3...19.0.4
[19.0.3]: https://github.com/orbinson/aem-groovy-console/compare/19.0.2...19.0.3
[19.0.2]: https://github.com/orbinson/aem-groovy-console/compare/19.0.1...19.0.2
[19.0.1]: https://github.com/orbinson/aem-groovy-console/compare/19.0.0...19.0.1
[19.0.0]: https://github.com/orbinson/aem-groovy-console/compare/18.0.3...19.0.0
[18.0.3]: https://github.com/orbinson/aem-groovy-console/compare/18.0.2...18.0.3
[18.0.2]: https://github.com/orbinson/aem-groovy-console/compare/18.0.1...18.0.2
[18.0.1]: https://github.com/orbinson/aem-groovy-console/compare/18.0.0...18.0.1
[18.0.0]: https://github.com/orbinson/aem-groovy-console/compare/17.0.0...18.0.0
[17.0.0]: https://github.com/orbinson/aem-groovy-console/releases/tag/17.0.0
