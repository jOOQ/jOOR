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
package org.joor;

/* [java-8] */

import java.io.Writer;
import java.util.Arrays;

import java.util.Collections;
import java.util.List;

import javax.annotation.processing.Processor;

/**
 * @author Lukas Eder
 */
public final class CompileOptions {

    final List<? extends Processor> processors;
    final List<String>              options;
    final ClassLoader               classLoader;
    final Writer                    writer;

    public CompileOptions() {
        this(
            Collections.emptyList(),
            Collections.emptyList(),
            null,
            null
        );
    }

    private CompileOptions(
        List<? extends Processor> processors,
        List<String> options,
        ClassLoader classLoader,
        Writer writer
    ) {
        this.processors = processors;
        this.options = options;
        this.classLoader = classLoader;
        this.writer = writer;
    }

    public final CompileOptions processors(Processor... newProcessors) {
        return processors(Arrays.asList(newProcessors));
    }

    public final CompileOptions processors(List<? extends Processor> newProcessors) {
        return new CompileOptions(newProcessors, options, classLoader, writer);
    }

    public final CompileOptions options(String... newOptions) {
        return options(Arrays.asList(newOptions));
    }

    public final CompileOptions options(List<String> newOptions) {
        return new CompileOptions(processors, newOptions, classLoader, writer);
    }

    final boolean hasOption(String opt) {
        for (String option : options)
            if (option.equalsIgnoreCase(opt))
                return true;

        return false;
    }

    public final CompileOptions classLoader(ClassLoader newClassLoader) {
        return new CompileOptions(processors, options, newClassLoader, writer);
    }

    /**
     * Append compiler output, including annotation processor diagnostics, to
     * the supplied writer when the compilation task returns, even if it
     * reports a compilation error. The caller is responsible for flushing
     * and closing the writer.
     *
     * @param newWriter the destination, or <code>null</code> to disable copying
     */
    public final CompileOptions writer(Writer newWriter) {
        return new CompileOptions(processors, options, classLoader, newWriter);
    }
}
/* [/java-8] */
