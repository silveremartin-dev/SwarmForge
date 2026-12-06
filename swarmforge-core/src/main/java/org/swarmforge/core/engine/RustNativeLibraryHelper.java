/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.engine;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure stateless helper for OS-aware discovery and classpath extraction of the native Rust shared library.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant (Google DeepMind)
 */
public final class RustNativeLibraryHelper {

    private static final Logger LOG = LoggerFactory.getLogger(RustNativeLibraryHelper.class);

    private RustNativeLibraryHelper() {}

    /**
     * Resolves the native shared library path from embedded classpath resources or local build targets.
     *
     * @param libBaseName Base library name (without OS prefix/suffix).
     * @return Absolute path to the shared library, or {@code null} if unavailable.
     */
    public static Path resolveNativeLibraryPath(String libBaseName) {
        String osName = System.getProperty("os.name", "").toLowerCase();
        String osArch = System.getProperty("os.arch", "").toLowerCase();

        String libFileName;
        String osSubdir;
        if (osName.contains("win")) {
            libFileName = libBaseName + ".dll";
            osSubdir = "windows";
        } else if (osName.contains("mac") || osName.contains("darwin")) {
            libFileName = "lib" + libBaseName + ".dylib";
            osSubdir = "macos";
        } else {
            libFileName = "lib" + libBaseName + ".so";
            osSubdir = "linux";
        }

        List<Path> candidatePaths = new ArrayList<>(List.of(
                Path.of(libFileName),
                Path.of("native", "swarmforge-core-rust", "target", "release", libFileName),
                Path.of("..", "native", "swarmforge-core-rust", "target", "release", libFileName),
                Path.of("target", "release", libFileName),
                Path.of("crates", "swarmforge-core-rust", "target", "release", libFileName),
                Path.of("libs", libFileName),
                Path.of("libs", osSubdir, libFileName)
        ));

        Path extractedResource = extractEmbeddedNativeLibrary(osSubdir, osArch, libFileName);
        if (extractedResource != null) {
            candidatePaths.add(0, extractedResource);
        }

        for (Path candidate : candidatePaths) {
            if (candidate != null && new File(candidate.toUri()).exists()) {
                return candidate.toAbsolutePath();
            }
        }
        return null;
    }

    private static Path extractEmbeddedNativeLibrary(String osSubdir, String osArch, String libFileName) {
        try {
            String resourcePath = "/native/" + osSubdir + "/" + libFileName;
            InputStream in = RustNativeLibraryHelper.class.getResourceAsStream(resourcePath);
            if (in == null) {
                resourcePath = "/native/" + osSubdir + "/" + osArch + "/" + libFileName;
                in = RustNativeLibraryHelper.class.getResourceAsStream(resourcePath);
            }
            if (in != null) {
                Path tempDir = Files.createTempDirectory("swarmforge_native_");
                Path targetPath = tempDir.resolve(libFileName);
                Files.copy(in, targetPath, StandardCopyOption.REPLACE_EXISTING);
                targetPath.toFile().deleteOnExit();
                return targetPath;
            }
        } catch (Exception ex) {
            LOG.debug("Embedded native library extraction bypassed: {}", ex.getMessage());
        }
        return null;
    }
}
