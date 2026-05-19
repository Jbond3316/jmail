package com.example.jmail.dev;

import org.apache.catalina.Context;
import org.apache.catalina.LifecycleException;
import org.apache.catalina.startup.Tomcat;
import org.apache.catalina.webresources.DirResourceSet;
import org.apache.catalina.webresources.StandardRoot;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Boots an embedded Apache Tomcat that serves the webapp directly from
 * {@code src/main/webapp}. Intended for local development only — the WAR
 * produced by {@code mvn package} is what you deploy to a real Tomcat.
 *
 * <p>Run with: {@code mvn -Pdev compile exec:java}
 *
 * <p>Configuration via system properties:
 * <ul>
 *   <li>{@code -Djmail.port=8080} — HTTP port</li>
 *   <li>{@code -Djmail.context=/} — servlet context path</li>
 * </ul>
 */
public final class EmbeddedServer {

    private EmbeddedServer() {}

    public static void main(String[] args) throws LifecycleException, java.io.IOException {
        int port = Integer.parseInt(System.getProperty("jmail.port", "8080"));
        String contextPath = System.getProperty("jmail.context", "");

        File webapp = new File("src/main/webapp").getAbsoluteFile();
        if (!webapp.isDirectory()) {
            throw new IllegalStateException("Expected webapp directory at " + webapp + " (run from project root)");
        }
        File classes = new File("target/classes").getAbsoluteFile();
        if (!classes.isDirectory()) {
            throw new IllegalStateException("Compiled classes not found at " + classes
                    + ". Run `mvn -Pdev compile` first.");
        }

        Path baseDir = Files.createTempDirectory("jmail-tomcat-");
        baseDir.toFile().deleteOnExit();

        Tomcat tomcat = new Tomcat();
        tomcat.setBaseDir(baseDir.toString());
        tomcat.setPort(port);
        tomcat.getConnector(); // initialise the connector

        // When launched via exec:java the JVM's system classloader doesn't see
        // tomcat-embed-core, so make the webapp delegate to *our* classloader
        // (which definitely has it). Without this, web.xml parsing blows up
        // with ClassNotFoundException on Tomcat's own internal classes.
        ClassLoader appLoader = EmbeddedServer.class.getClassLoader();
        tomcat.getHost().setParentClassLoader(appLoader);

        Context ctx = tomcat.addWebapp(contextPath, webapp.getAbsolutePath());
        ctx.setParentClassLoader(appLoader);

        // Make compiled classes visible to the webapp classloader.
        StandardRoot resources = new StandardRoot(ctx);
        resources.addPreResources(new DirResourceSet(resources, "/WEB-INF/classes",
                classes.getAbsolutePath(), "/"));
        ctx.setResources(resources);

        tomcat.start();
        System.out.println();
        System.out.println("==============================================");
        System.out.println("  jmail running at http://localhost:" + port + (contextPath.isEmpty() ? "/" : contextPath));
        System.out.println("  Press Ctrl-C to stop.");
        System.out.println("==============================================");
        System.out.println();
        tomcat.getServer().await();
    }
}
