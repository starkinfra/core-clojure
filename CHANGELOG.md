# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/)
and this project adheres to the following versioning pattern:

Given a version number MAJOR.MINOR.PATCH, increment:

- MAJOR version when the **API** version is incremented. This may include backwards incompatible changes;
- MINOR version when **breaking changes** are introduced OR **new functionalities** are added in a backwards compatible manner;
- PATCH version when backwards compatible bug **fixes** are implemented.

## [Unreleased]
### Added
- patch-multi function, the PATCH counterpart of post-multi, to update several resources in one request
- ApiClient user
### Fixed
- plural of resource names ending in "ch", "sh" or "x", which now take "es" (speech becomes speeches)
- Access-Id of Organization users with a workspace, which now includes "/workspace/<id>"

## [0.2.0] - 2024-09-16
### Added
- kebab to camel parser
- Api parser

## [0.1.0] - 2024-08-01
### Added
- stark core resources
