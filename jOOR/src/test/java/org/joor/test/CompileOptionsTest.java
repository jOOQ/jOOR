/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.joor.test;

/* [java-8] */

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.io.Serializable;
import java.io.StringWriter;
import java.io.Writer;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.Completion;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.Processor;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;

import org.joor.CompileOptions;
import org.joor.Reflect;
import org.joor.ReflectException;
import org.junit.Test;

/**
 * @author Lukas Eder
 */
public class CompileOptionsTest {

    @Test
    public void testCompileWithCustomClassLoader() throws Exception {
        AtomicBoolean called = new AtomicBoolean();
        CompileOptions co = new CompileOptions().classLoader(new ClassLoader() {

            protected Class<?> findClass(String name) {
                called.set(true);
                return Object.class;
            }

            public Class<?> loadClass(String name) {
                called.set(true);
                return Object.class;
            }
        });

        String className = "com.example.CompileWithCustomClassLoader";
        String classCode =
                "package com.example;\n" +
                        "class CompileWithCustomClassLoader implements java.io.Serializable {}\n";

        Object o1 = Reflect.compile(className, classCode).create().get();
        assertEquals(className, o1.getClass().getName());
        assertTrue(o1 instanceof Serializable);

        Object o2 = Reflect.compile(className, classCode, co).create().get();
        assertTrue(called.get());
        assertEquals("java.lang.Object", o2.getClass().getName());
        assertFalse(o2 instanceof Serializable);
    }
    @Test
    public void testCompileWithExtraOptions() {
        assertEquals("org.joor.test.Source7OK", Reflect.compile(
            "org.joor.test.Source7OK",
            "package org.joor.test; "
                + "public class Source7OK {"
                + "}",
            new CompileOptions().options("-source", "7")
        ).type().getName());

        try {
            Reflect.compile(
                "org.joor.test.Source7NOK",
                "package org.joor.test; "
                    + "public interface Source7NOK {"
                    + "    default void m() {}"
                    + "}",
                new CompileOptions().options("-source", "7")
            ).type();

            fail("Class should not compile with source level 7");
        }
        catch (ReflectException expected) {}

        assertEquals("org.joor.test.Source8OK", Reflect.compile(
            "org.joor.test.Source8OK",
            "package org.joor.test; "
                + "public interface Source8OK {"
                + "    default void m() {}"
                + "}",
            new CompileOptions().options("-source", "8")
        ).type().getName());

        try {
            Reflect.compile(
                "org.joor.test.Source8NOK",
                "package org.joor.test; "
                    + "public interface Source8NOK {"
                    + "    private void m() {}"
                    + "}",
                new CompileOptions().options("-source", "8")
            ).create().get();

            fail("Class should not compile with source level 8");
        }
        catch (ReflectException expected) {}

        try {
            Reflect.compile(
                "org.joor.test.Invalid",
                "package org.joor.test; "
                    + "public class Invalid {"
                    + "}",
                new CompileOptions().options("-invalidflag")
            );

            fail("Expected ReflectException for -invalidflag");
        }
        catch (ReflectException expected) {
            assertTrue(expected.getCause() instanceof IllegalArgumentException);
        }
    }

    @Test
    public void testCompileWithAnnotationProcessors() throws Exception {
        AProcessor p = new AProcessor();

        try {
            Reflect.compile(
                "org.joor.test.FailAnnotationProcessing",
                "package org.joor.test; "
              + "@A "
              + "public class FailAnnotationProcessing {"
              + "}",
                new CompileOptions().processors(p)
            ).create().get();

            fail("Expected ReflectException for bad annotation");
        }
        catch (ReflectException expected) {
            assertFalse(p.processed);
        }

        Reflect.compile(
            "org.joor.test.SucceedAnnotationProcessing",
            "package org.joor.test; "
          + "@A @B "
          + "public class SucceedAnnotationProcessing {"
          + "}",
            new CompileOptions().processors(p)
        ).create().get();
        assertTrue(p.processed);
    }

    @Test
    public void testCompileWithGeneratedPackageInfo() {
        assertEquals("org.joor.test.GeneratedPackageInfoTest", compileWithGeneratedSource(
            "GeneratedPackageInfoTest", "", "package-info", "package org.joor.test;"
        ).getName());
    }

    @Test
    public void testCompileWithGeneratedClass() {
        Class<?> type = compileWithGeneratedSource(
            "GeneratedClassTest", "public int value() { return GeneratedValue.value(); }",
            "GeneratedValue", "package org.joor.test; class GeneratedValue {"
                            + " static int value() { return 42; } }"
        );
        assertEquals(42, (int) Reflect.onClass(type).create().call("value").get());
    }

    private Class<?> compileWithGeneratedSource(String mainName, String mainBody,
            String generatedName, String generatedSource) {
        Class<?> type = Reflect.compile(
            "org.joor.test." + mainName,
            "package org.joor.test; public class " + mainName + " {" + mainBody + "}",
            new CompileOptions().processors(new AbstractProcessor() {
                private boolean generated;

                @Override
                public Set<String> getSupportedAnnotationTypes() {
                    return Collections.singleton("*");
                }

                @Override
                public SourceVersion getSupportedSourceVersion() {
                    return SourceVersion.latestSupported();
                }

                @Override
                public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
                    if (!generated) {
                        generated = true;

                        try (Writer writer = processingEnv.getFiler()
                                .createSourceFile("org.joor.test." + generatedName).openWriter()) {
                            writer.write(generatedSource);
                        }
                        catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    }

                    return false;
                }
            })
        ).type();

        return type;
    }

    static class AProcessor implements Processor {
        boolean processed;

        @Override
        public Set<String> getSupportedOptions() {
            return Collections.emptySet();
        }

        @Override
        public Set<String> getSupportedAnnotationTypes() {
            return Collections.singleton("*");
        }

        @Override
        public SourceVersion getSupportedSourceVersion() {
            return SourceVersion.RELEASE_8;
        }

        @Override
        public void init(ProcessingEnvironment processingEnv) {
        }

        @Override
        public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
            for (TypeElement e1 : annotations)
                if (e1.getQualifiedName().contentEquals(A.class.getName()))
                    for (Element e2 : roundEnv.getElementsAnnotatedWith(e1))
                        if (e2.getAnnotation(B.class) == null)
                            throw new RuntimeException("Annotation A must be accompanied by annotation B");

            this.processed = true;
            return false;
        }

        @Override
        public Iterable<? extends Completion> getCompletions(Element element, AnnotationMirror annotation, ExecutableElement member, String userText) {
            return Collections.emptyList();
        }
    }

    /**
     * -proc:only is a standard option and should be supported.
     * see https://docs.oracle.com/javase/7/docs/technotes/tools/windows/javac.html
     */
    @Test
    public void testCompileProcOnly() {
        AProcessor p = new AProcessor();

        try {
            Reflect.compile(
                "p.D",
                "package p; public class D extends B {} class B {}",
                new CompileOptions().options("-proc:only").processors(p)
            );

            fail("-proc:only does not produce compilation output");
        }
        catch (ReflectException expected) {
            assertTrue(p.processed);
        }
    }

    @Test
    public void testProcessorOutput() {
        StringWriter out = new StringWriter();
        CompileOptions options = new CompileOptions().writer(out).processors(new AProcessor() {
            @Override
            public void init(ProcessingEnvironment env) {
                env.getMessager().printMessage(Diagnostic.Kind.NOTE, "processor message");
            }
        });

        Reflect.process("p.Message", "package p; public class Message {}", options);
        assertTrue(out.toString().contains("processor message"));
    }

    @Test
    public void testCompilerErrorOutput() {
        StringWriter out = new StringWriter();
        try {
            Reflect.compile("p.Invalid", "package p; public class Invalid extends MissingType {}",
                new CompileOptions().writer(out));
            fail("Class should not compile");
        }
        catch (ReflectException expected) {
            assertTrue(out.toString().contains("MissingType"));
            assertTrue(expected.getMessage().contains(out.toString()));
        }
    }

    @Test
    public void testProcess() {
        AProcessor p = new AProcessor();
        Reflect.process(
            "p.D",
            "package p; public class D extends B {} class B {}",
            new CompileOptions().processors(p)
        );

        assertTrue(p.processed);
    }
}

@interface A {}
@interface B {}

/* [/java-8] */