/*
 * MIT License
 * Copyright (c) 2024-2026 Silvere Martin-Michiellot
 */
package org.ether.society.engines.compiler;

import org.ether.society.core.engine.AbstractSimulationEngine;
import org.ether.society.core.engine.EngineTier;

import org.ether.society.i18n.I18n;
import org.ether.society.network.EtherSecurityAuditLogger;

import org.ether.society.core.engine.SimulationEngineModule;
import org.ether.society.core.engine.SimulationEngineRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dynamic Runtime Java Compiler & JIT Engine Loader for Ether.
 * Allows users to import external .java simulation engine files at runtime,
 * validates security constraints via static AST/source inspection,
 * compiles them safely, registers them into the SimulationEngineRegistry,
 * and integrates them into the ScenarioEngineJITCompiler execution pipeline.
 *
 * @author Silvere Martin-Michiellot
 * @version 1.0.0-beta.3
 */
public class DynamicEngineCompiler {
    private static final Logger logger = LoggerFactory.getLogger(DynamicEngineCompiler.class);

    private static final Pattern PACKAGE_PATTERN = Pattern.compile("^\\s*package\\s+([a-zA-Z0-9_.]+)\\s*;", Pattern.MULTILINE);

    // List of dangerous tokens/APIs strictly forbidden in custom user engine scripts
    private static final List<String> FORBIDDEN_TOKENS = List.of(
            "java.lang.Runtime",
            "Runtime.getRuntime",
            "Runtime",
            "ProcessBuilder",
            "Process",
            "System.exit",
            "System.load",
            "System.loadLibrary",
            "System.setSecurityManager",
            "System.getenv",
            "System.getProperty",
            "System.setProperty",
            "sun.misc.Unsafe",
            "jdk.internal",
            "java.lang.reflect",
            "Class.forName",
            "MethodHandles",
            "java.net.",
            "javax.net.",
            "Socket",
            "ServerSocket",
            "URLClassLoader",
            "ClassLoader",
            "javax.tools.",
            "java.io.",
            "java.io.File",
            "FileInputStream",
            "FileOutputStream",
            "RandomAccessFile",
            "java.nio.file.",
            "Native",
            "JNI",
            "ScriptEngine",
            "java.lang.foreign",
            "FileWriter",
            "FileReader",
            "PrintWriter",
            "FileChannel",
            "VarHandle",
            "ExecutorService",
            "new Thread",
            "extends Thread",
            "ForkJoinPool",
            "CompletableFuture",
            "import static",
            "java.lang.System",
            "getMethod",
            "getDeclaredMethod",
            "getMethods",
            "getDeclaredMethods",
            "getConstructor",
            "getDeclaredConstructor",
            "getField",
            "getDeclaredField",
            "setAccessible",
            ".invoke(",
            "getClassLoader"
    );

    private static final java.util.List<URLClassLoader> activePluginLoaders = new java.util.concurrent.CopyOnWriteArrayList<>();

    public record CompilationResult(boolean success, String engineName, String message, SimulationEngineModule plugin) {}

    /**
     * Statically inspects the Java source code to ensure it satisfies security sandboxing rules.
     *
     * @param sourceCode The raw Java source string
     * @return null if code is safe, or a security violation error description
     */
    public static String validateSourceCodeSecurity(String sourceCode) {
        if (sourceCode == null || sourceCode.isBlank()) {
            return "Empty or null source code.";
        }
        if (sourceCode.contains("\\u") || sourceCode.contains("\\U")) {
            String auditMsg = "Security Violation: Unicode escape sequences are forbidden in custom engine source.";
            EtherSecurityAuditLogger.logAuditEvent("SECURITY_VIOLATION", "DynamicEngineCompiler", auditMsg);
            return auditMsg;
        }
        // Lexically strip genuine Java comments outside string/char/text-block literals
        String stripped = stripJavaCommentsLexically(sourceCode);
        String collapsed = stripped.replaceAll("\\s+", " ");
        String compactDot = stripped.replaceAll("\\s*\\.\\s*", ".");
        for (String forbidden : FORBIDDEN_TOKENS) {
            if (stripped.contains(forbidden) || collapsed.contains(forbidden) || compactDot.contains(forbidden)) {
                String auditMsg = "Security Violation: Custom engine contains forbidden API token '" + forbidden + "'";
                EtherSecurityAuditLogger.logAuditEvent("SECURITY_VIOLATION", "DynamicEngineCompiler", auditMsg);
                return auditMsg;
            }
        }
        return null;
    }

    /**
     * Strips genuine Java line ({@code //}) and block ({@code /* ... *\/}) comments while
     * preserving string literals, text blocks, and character literals verbatim so literal
     * delimiters like {@code "/*"} or {@code "//"} cannot hide executable tokens.
     */
    private static String stripJavaCommentsLexically(String src) {
        int len = src.length();
        StringBuilder out = new StringBuilder(len);
        int i = 0;
        while (i < len) {
            char c = src.charAt(i);
            // Text block """..."""
            if (c == '"' && i + 2 < len && src.charAt(i + 1) == '"' && src.charAt(i + 2) == '"') {
                out.append("\"\"\"");
                i += 3;
                while (i < len) {
                    char ch = src.charAt(i);
                    if (ch == '\\' && i + 1 < len) {
                        out.append(ch).append(src.charAt(i + 1));
                        i += 2;
                    } else if (ch == '"' && i + 2 < len && src.charAt(i + 1) == '"' && src.charAt(i + 2) == '"') {
                        out.append("\"\"\"");
                        i += 3;
                        break;
                    } else {
                        out.append(ch);
                        i++;
                    }
                }
                continue;
            }
            // String literal "..."
            if (c == '"') {
                out.append(c);
                i++;
                while (i < len) {
                    char ch = src.charAt(i);
                    out.append(ch);
                    i++;
                    if (ch == '\\' && i < len) {
                        out.append(src.charAt(i));
                        i++;
                    } else if (ch == '"' || ch == '\n' || ch == '\r') {
                        break;
                    }
                }
                continue;
            }
            // Char literal '...'
            if (c == '\'') {
                out.append(c);
                i++;
                while (i < len) {
                    char ch = src.charAt(i);
                    out.append(ch);
                    i++;
                    if (ch == '\\' && i < len) {
                        out.append(src.charAt(i));
                        i++;
                    } else if (ch == '\'' || ch == '\n' || ch == '\r') {
                        break;
                    }
                }
                continue;
            }
            // Line comment //
            if (c == '/' && i + 1 < len && src.charAt(i + 1) == '/') {
                out.append(' ');
                i += 2;
                while (i < len && src.charAt(i) != '\n' && src.charAt(i) != '\r') {
                    i++;
                }
                continue;
            }
            // Block comment /* ... */
            if (c == '/' && i + 1 < len && src.charAt(i + 1) == '*') {
                out.append(' ');
                i += 2;
                while (i + 1 < len && !(src.charAt(i) == '*' && src.charAt(i + 1) == '/')) {
                    i++;
                }
                i = (i + 1 < len) ? i + 2 : len;
                continue;
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    /**
     * Compiles and loads a custom Java source file (.java) at runtime.
     *
     * @param javaSourceFile The .java source file to compile
     * @return CompilationResult containing status and instantiated engine plugin
     */
    public static CompilationResult compileAndLoadEngine(File javaSourceFile) {
        if (javaSourceFile == null || !javaSourceFile.exists()) {
            return new CompilationResult(false, null, 
                    I18n.getOrDefault("dynamic_engine.error.file_not_found", "The specified Java source file does not exist."), null);
        }

        try {
            String fileName = javaSourceFile.getName();
            if (!fileName.endsWith(".java")) {
                return new CompilationResult(false, null, 
                        I18n.getOrDefault("dynamic_engine.error.not_java", "The file must have a .java extension."), null);
            }

            String sourceCode = Files.readString(javaSourceFile.toPath());

            // 1. Static Security Validation
            String securityViolation = validateSourceCodeSecurity(sourceCode);
            if (securityViolation != null) {
                logger.warn(" Rejected untrusted engine file '{}': {}", fileName, securityViolation);
                return new CompilationResult(false, fileName, "Security Error: " + securityViolation, null);
            }

            String simpleClassName = fileName.substring(0, fileName.lastIndexOf('.'));
            String fullClassName = simpleClassName;

            Matcher matcher = PACKAGE_PATTERN.matcher(sourceCode);
            if (matcher.find()) {
                fullClassName = matcher.group(1) + "." + simpleClassName;
            }

            Path outputDir = org.ether.society.config.EtherPaths.getEnginesCompiledDir();
            Files.createDirectories(outputDir);

            JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
            if (compiler == null) {
                return new CompilationResult(false, simpleClassName, 
                        I18n.getOrDefault("dynamic_engine.error.no_jdk", "Java JDK Compiler (javac) not detected in current execution environment. JDK 21+ required for on-the-fly compilation."), null);
            }

            java.io.ByteArrayOutputStream errStream = new java.io.ByteArrayOutputStream();
            String classpath = System.getProperty("java.class.path", "");
            int compilationResult = compiler.run(null, null, errStream,
                    "-cp", classpath,
                    "-d", outputDir.toString(),
                    javaSourceFile.getAbsolutePath());

            if (compilationResult != 0) {
                String diag = errStream.toString(java.nio.charset.StandardCharsets.UTF_8).trim();
                return new CompilationResult(false, simpleClassName,
                        I18n.getOrDefault("dynamic_engine.error.javac_failed", "Javac compilation error for: ") + fileName
                                + (diag.isEmpty() ? "" : "\n" + diag), null);
            }

            // 2. Load class using an isolated URLClassLoader (kept alive so previously registered plugins stay functional)
            URL[] urls = new URL[]{outputDir.toUri().toURL()};
            URLClassLoader pluginLoader = new URLClassLoader(urls, DynamicEngineCompiler.class.getClassLoader());
            activePluginLoaders.add(pluginLoader);

            Class<?> loadedClass = pluginLoader.loadClass(fullClassName);
            
            if (!SimulationEngineModule.class.isAssignableFrom(loadedClass)) {
                return new CompilationResult(false, simpleClassName, 
                        I18n.getOrDefault("dynamic_engine.error.not_plugin", "Class must implement org.ether.society.core.engine.SimulationEngineModule"), null);
            }

            SimulationEngineModule pluginInstance = (SimulationEngineModule) loadedClass.getDeclaredConstructor().newInstance();

            // 3. Register in SimulationEngineRegistry
            SimulationEngineRegistry.getInstance().register(pluginInstance);

            EtherSecurityAuditLogger.logAuditEvent("ENGINE_LOADED", "DynamicEngineCompiler", "Loaded custom engine: " + fullClassName);
            logger.info("⚡ Custom Engine '{}' successfully verified, compiled & registered into SimulationEngineRegistry!", fullClassName);
            return new CompilationResult(true, simpleClassName, 
                    I18n.getOrDefault("dynamic_engine.status.success", "Engine compiled and registered successfully!"), pluginInstance);

        } catch (Exception e) {
            logger.error("Failed to dynamically compile and load engine: {}", javaSourceFile.getName(), e);
            return new CompilationResult(false, javaSourceFile.getName(), 
                    I18n.getOrDefault("dynamic_engine.error.generic", "Execution error: ") + e.getMessage(), null);
        }
    }

    /**
     * Generates a template .java file for user custom simulation engine development.
     */
    public static String generateEngineTemplateCode(String engineName) {
        return String.format("""
            package org.ether.society.engines.compiler;

            import org.ether.society.core.dod.WorldBuffer;
            import org.ether.society.core.engine.AbstractSimulationEngine;
            import org.ether.society.core.engine.EngineTier;

            /**
             * Custom Simulation Engine for Ether Framework.
             * Implements the {@code SimulationEngineModule} contract for deterministic cliodynamic simulation.
             */
            public class %1$s extends AbstractSimulationEngine {

                public %1$s() {
                    super("%1$s", "%1$s", EngineTier.TIER_2_CLIODYNAMIC);
                }

                @Override
                public void tick(WorldBuffer buffer, double dtYears, double dtMonthly) {
                    if (buffer == null) return;
                    float[] biomassArr = buffer.getBiomassNatural();
                    if (biomassArr == null) return;

                    int capacity = buffer.getCapacity();
                    for (int i = 0; i < capacity; i++) {
                        biomassArr[i] = (float) (biomassArr[i] * (1.0 + 0.01 * dtYears));
                    }
                }
            }
            """, engineName);
    }
}




