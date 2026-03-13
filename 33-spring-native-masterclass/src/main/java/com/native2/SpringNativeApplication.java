package com.native2;

import com.native2.hints.NativeRuntimeHints;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ImportRuntimeHints;

/**
 * Spring Native Masterclass — demonstrates GraalVM native-image preparation patterns.
 *
 * Key annotations used here:
 *  - @ImportRuntimeHints  : registers custom RuntimeHintsRegistrar at build time
 *  - @RegisterReflectionForBinding : shortcut to register top-level types for reflection
 *
 * The actual native build is triggered via: mvn -Pnative native:compile
 * For standard JVM testing: mvn test
 */
@SpringBootApplication
@ImportRuntimeHints(NativeRuntimeHints.class)
public class SpringNativeApplication {

    public static void main(String[] args) {
        SpringApplication.run(SpringNativeApplication.class, args);
    }
}
