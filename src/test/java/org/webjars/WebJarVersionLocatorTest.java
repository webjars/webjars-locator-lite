package org.webjars;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

class WebJarVersionLocatorTest {

    @Test
    void invalid_webjar_path_should_return_null() {
        assertNull(new WebJarVersionLocator().version("foo"));
    }

    @Test
    void should_get_a_webjar_version() {
        assertVersionResolves("3.1.1", "bootswatch-yeti", new WebJarVersionLocator().version("bootswatch-yeti"));
    }

    @Test
    void should_find_good_custom_webjar_version() {
        assertVersionResolves("3.2.1", "goodwebjar", new WebJarVersionLocator().version("goodwebjar"));
    }

    @Test
    void should_not_find_bad_custom_webjar_version() {
        assertNull(new WebJarVersionLocator().version("badwebjar"));
    }

    @Test
    void should_find_bower_webjar_version() {
        assertVersionResolves("2.3.2", "js-base64", new WebJarVersionLocator().version("js-base64"));
    }

    @Test
    void webjar_version_doesnt_match_path() {
        assertVersionResolves("3.1.1", "bootstrap", new WebJarVersionLocator().version("bootstrap"));
    }

    @Test
    void full_path_exists_version_not_supplied() {
        assertFullPathResolves(WebJarVersionLocator.WEBJARS_PATH_PREFIX + "/bootstrap/3.1.1/js/bootstrap.js", new WebJarVersionLocator().fullPath("bootstrap", "js/bootstrap.js"));
    }

    @Test
    void path_exists_version_not_supplied() {
        assertPathResolves("bootstrap/3.1.1/js/bootstrap.js", new WebJarVersionLocator().path("bootstrap", "js/bootstrap.js"));
    }

    @Test
    void full_path_exists_with_version_supplied() {
        assertFullPathResolves(WebJarVersionLocator.WEBJARS_PATH_PREFIX + "/bootstrap/3.1.1/js/bootstrap.js", new WebJarVersionLocator().fullPath("bootstrap", "3.1.1/js/bootstrap.js"));
    }

    @Test
    void path_exists_with_version_supplied() {
        assertPathResolves("bootstrap/3.1.1/js/bootstrap.js", new WebJarVersionLocator().path("bootstrap", "3.1.1/js/bootstrap.js"));
    }

    @Test
    void cache_is_populated_on_lookup() {
        AtomicBoolean shouldInspect = new AtomicBoolean(false);
        AtomicInteger numLookups = new AtomicInteger(0);

        @NullMarked
        class InspectableCache implements WebJarCache {
            final ConcurrentHashMap<String, Optional<String>> cache = new ConcurrentHashMap<>();

            @Override
            public Optional<String> computeIfAbsent(String key, Function<String, Optional<String>> function) {
                Function<String, Optional<String>> inspectableFunction = function.andThen((value) -> {
                    if(shouldInspect.get()) {
                        numLookups.incrementAndGet();
                    }
                    return value;
                });
                return cache.computeIfAbsent(key, inspectableFunction);
            }
        }

        final WebJarVersionLocator webJarVersionLocator = new WebJarVersionLocator(new InspectableCache());
        // enable inspection after webJarVersionLocator has been constructed, to ignore lookups caused by loading webjars-locator.properties
        shouldInspect.set(true);

        assertVersionResolves("3.1.1", "bootstrap", webJarVersionLocator.version("bootstrap"));
        assertEquals(1, numLookups.get());
        // should hit the cache and produce the same value
        assertVersionResolves("3.1.1", "bootstrap", webJarVersionLocator.version("bootstrap"));
        assertEquals(1, numLookups.get());

        // version is already cached so we shouldn't hit it again
        assertFullPathResolves(WebJarVersionLocator.WEBJARS_PATH_PREFIX + "/bootstrap/3.1.1/js/bootstrap.js", webJarVersionLocator.fullPath("bootstrap", "js/bootstrap.js"));
        assertEquals(1, numLookups.get());

        // make sure we don't hit the cache for another file in the already resolved WebJar
        assertFullPathResolves(WebJarVersionLocator.WEBJARS_PATH_PREFIX + "/bootstrap/3.1.1/css/bootstrap.css", webJarVersionLocator.fullPath("bootstrap", "css/bootstrap.css"));
        assertEquals(1, numLookups.get());

        // another WebJar should hit the cache but only once
        assertVersionResolves("3.1.1", "bootswatch-yeti", webJarVersionLocator.version("bootswatch-yeti"));
        assertEquals(2, numLookups.get());

        assertVersionResolves("3.1.1", "bootswatch-yeti", webJarVersionLocator.version("bootswatch-yeti"));
        assertEquals(2, numLookups.get());

        assertNull(webJarVersionLocator.version("asdf"));
        assertEquals(3, numLookups.get());

        assertNull(webJarVersionLocator.version("asdf"));
        assertEquals(3, numLookups.get());
    }

    @Test
    void version_rejects_parent_directory_traversal_in_webjar_name() {
        assertNull(new WebJarVersionLocator().version("../../../../etc/bootstrap"));
    }

    @Test
    void groupid_rejects_parent_directory_traversal_in_webjar_name() {
        assertNull(new WebJarVersionLocator().groupId("../../../../etc/bootstrap"));
    }

    @Test
    void path_rejects_parent_directory_traversal_in_file_path() {
        assertNull(new WebJarVersionLocator().path("bootstrap", "../../../../../../etc/passwd"));
    }

    @Test
    void full_path_rejects_parent_directory_traversal_in_file_path() {
        assertNull(new WebJarVersionLocator().fullPath("bootstrap", "../../../../../../etc/passwd"));
    }

    @Test
    void path_rejects_backslash_parent_directory_traversal_in_file_path() {
        assertNull(new WebJarVersionLocator().path("bootstrap", "..\\..\\..\\..\\etc\\passwd"));
    }

    @Test
    void has_parent_traversal_detects_dot_dot_segments() {
        final WebJarVersionLocator webJarVersionLocator = new WebJarVersionLocator();

        assertEquals(true, webJarVersionLocator.hasParentTraversal(".."));
        assertEquals(true, webJarVersionLocator.hasParentTraversal("../foo"));
        assertEquals(true, webJarVersionLocator.hasParentTraversal("foo/.."));
        assertEquals(true, webJarVersionLocator.hasParentTraversal("foo/../bar"));
        assertEquals(true, webJarVersionLocator.hasParentTraversal("foo/../../bar"));
        assertEquals(true, webJarVersionLocator.hasParentTraversal("..\\foo"));
        assertEquals(true, webJarVersionLocator.hasParentTraversal("foo\\..\\bar"));
        assertEquals(true, webJarVersionLocator.hasParentTraversal("foo/..\\bar"));

        assertEquals(false, webJarVersionLocator.hasParentTraversal("foo"));
        assertEquals(false, webJarVersionLocator.hasParentTraversal("foo/bar"));
        assertEquals(false, webJarVersionLocator.hasParentTraversal("foo..bar"));
        assertEquals(false, webJarVersionLocator.hasParentTraversal("foo\\bar..baz"));
        assertEquals(false, webJarVersionLocator.hasParentTraversal("1.14.2+1"));
    }

    @Test
    void groupid_works_for_classic() {
        assertEquals("org.webjars", new WebJarVersionLocator().groupId("bootstrap"));
    }

    @Test
    void groupid_works_for_npm() {
        assertEquals("org.webjars.npm", new WebJarVersionLocator().groupId("jquery"));
    }

    @Test
    void version_works_for_qrcodejs() {
        final WebJarVersionLocator webJarVersionLocator = new WebJarVersionLocator();
        assertVersionResolves("04f46c6", "qrcodejs", webJarVersionLocator.version("qrcodejs"));
    }

    @Test
    void full_path_works_for_qrcodejs() {
        final WebJarVersionLocator webJarVersionLocator = new WebJarVersionLocator();
        assertFullPathResolves(WebJarVersionLocator.WEBJARS_PATH_PREFIX + "/qrcodejs/04f46c6/qrcode.js", webJarVersionLocator.fullPath("qrcodejs", "qrcode.js"));
    }

    @Test
    void version_works_when_full_version_contains_dash() {
        final WebJarVersionLocator webJarVersionLocator = new WebJarVersionLocator();
        assertVersionResolves("18.0.0-rc.3", "react", webJarVersionLocator.version("react"));
    }

    @Test
    void full_path_works_when_full_version_contains_dash() {
        final WebJarVersionLocator webJarVersionLocator = new WebJarVersionLocator();
        assertFullPathResolves(WebJarVersionLocator.WEBJARS_PATH_PREFIX + "/react/18.0.0-rc.3/index.js", webJarVersionLocator.fullPath("react", "index.js"));
    }

    @Test
    void version_works_for_semver_build_metadata() {
        final WebJarVersionLocator webJarVersionLocator = new WebJarVersionLocator();
        assertVersionResolves("1.14.2", "jquery-ui", webJarVersionLocator.version("jquery-ui"));
    }

    @Test
    void full_path_works_for_semver_build_metadata() {
        final WebJarVersionLocator webJarVersionLocator = new WebJarVersionLocator();
        assertFullPathResolves(WebJarVersionLocator.WEBJARS_PATH_PREFIX + "/jquery-ui/1.14.2/jquery-ui.css", webJarVersionLocator.fullPath("jquery-ui", "jquery-ui.css"));
    }

    private static void assertVersionResolves(String expectedVersion, String webJarName, String actualVersion) {
        assertEquals(expectedVersion, actualVersion);
        assertResourceExists(String.format("%s/%s/%s", WebJarVersionLocator.WEBJARS_PATH_PREFIX, webJarName, actualVersion));
    }

    private static void assertPathResolves(String expectedPath, String actualPath) {
        assertEquals(expectedPath, actualPath);
        assertResourceExists(WebJarVersionLocator.WEBJARS_PATH_PREFIX + "/" + actualPath);
    }

    private static void assertFullPathResolves(String expectedPath, String actualPath) {
        assertEquals(expectedPath, actualPath);
        assertResourceExists(actualPath);
    }

    private static void assertResourceExists(String resourcePath) {
        assertNotNull(WebJarVersionLocatorTest.class.getResource("/" + resourcePath),
                () -> "Resolved classpath resource does not exist: " + resourcePath);
    }
}
