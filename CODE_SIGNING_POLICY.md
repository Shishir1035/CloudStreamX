# Code signing policy

CloudStreamX is open source (GPL-3.0) and its release binaries are built from this repository by GitHub Actions
(`.github/workflows/release.yml`) from a tagged commit. Nothing is built or uploaded by hand.

## Status

The Windows installer (`CloudStreamX-v<version>-Setup-x64.exe`) is **currently unsigned**. We have applied for free
code signing for open source projects from SignPath Foundation. This page will be updated, and the attribution line
below added, once signing is in use. Android APKs are signed with this project's own key (see the release workflow).

<!-- Add once approved:
Free code signing provided by [SignPath.io](https://about.signpath.io), certificate by [SignPath Foundation](https://signpath.org)
-->

## Team roles

| Role | Who | Responsibility |
|---|---|---|
| Authors | [@Shishir1035](https://github.com/Shishir1035) | Trusted to change the source code without additional review |
| Reviewers | [@Shishir1035](https://github.com/Shishir1035) | Review every change proposed by anyone who is not an author (pull requests) |
| Approvers | [@Shishir1035](https://github.com/Shishir1035) | Approve each signing request, i.e. decide that a release may be signed |

All team members use multi-factor authentication on GitHub and on SignPath.

## What gets signed

Only release builds produced by the GitHub Actions release workflow from a `vX.Y.Z` tag on the `main` branch. Every
signing request needs manual approval. Signed files carry the product name `CloudStreamX` and the release version.

## Privacy

CloudStreamX collects no analytics, telemetry or personal data and has no account system. It connects only to the
servers needed for what you ask it to do: the extension repositories and content providers you add, and GitHub to
check for new CloudStreamX releases. Extensions are third-party software with their own behavior and privacy practices;
CloudStreamX does not host or endorse any content.

## Third-party components

CloudStreamX is derived from [CloudStream](https://github.com/recloudstream/cloudstream) by the reCloudStream team
and bundles unsigned upstream binaries such as the Java runtime and [mpv](https://mpv.io) in the Windows installer.
