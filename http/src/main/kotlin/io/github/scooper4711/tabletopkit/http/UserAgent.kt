package io.github.scooper4711.tabletopkit.http

/**
 * How the suite's apps name themselves to a site, so it can tell their requests apart:
 * "<App>/<version> (Tableside Toolkit; +https://www.tablesidetoolkit.com)". An app that must look like a browser puts
 * the browser's text in front itself.
 */
fun suiteUserAgent(app: String, version: String): String =
    "$app/$version (Tableside Toolkit; +https://www.tablesidetoolkit.com)"
