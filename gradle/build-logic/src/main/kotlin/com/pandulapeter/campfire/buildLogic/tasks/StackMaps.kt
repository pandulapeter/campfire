/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.buildLogic.tasks

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import java.io.File
import java.nio.file.FileSystems
import java.nio.file.Files

/**
 * Has ASM compute the stack maps of the [classNames] that [jar] holds from their bytecode again, in place, and returns
 * the names it rewrote. ProGuard's optimizer writes correct code whose stack maps can still be wrong: after its dead
 * code passes it marks a `long` or `double` local as live at a branch target although the code before it overwrote half
 * of its slots, and no keep rule stops it, since a kept method's body is still optimized. The frames say nothing the
 * code does not, so computing them again repairs the class without giving up the optimization; code the verifier
 * refuses for any other reason is still refused with the new frames.
 */
fun recomputeStackMaps(jar: File, classNames: Collection<String>): List<String> =
    FileSystems.newFileSystem(jar.toPath()).use { zip ->
        val classBytes = { internalName: String ->
            zip.getPath("$internalName.class").takeIf(Files::exists)?.let(Files::readAllBytes)
                ?: ClassLoader.getSystemResourceAsStream("$internalName.class")?.use { it.readBytes() }
        }
        classNames.mapNotNull { name ->
            zip.getPath("${name.replace('.', '/')}.class").takeIf(Files::exists)?.let { path ->
                Files.write(path, recomputeStackMaps(Files.readAllBytes(path), classBytes))
                name
            }
        }
    }

/**
 * Returns [bytes], a class file, with every stack map computed from its code again. [classBytes] finds a class file by
 * its internal name, so that the merge of two branches can name the closest class both types share.
 */
fun recomputeStackMaps(bytes: ByteArray, classBytes: (String) -> ByteArray?): ByteArray {
    val writer = object : ClassWriter(COMPUTE_FRAMES) {
        override fun getCommonSuperClass(type1: String, type2: String): String {
            val ancestors1 = ancestors(type1)
            val ancestors2 = ancestors(type2)
            // A merge involving an interface is typed as Object, as the verifier itself treats interfaces.
            if (ancestors1 == null || ancestors2 == null) return OBJECT
            return ancestors2.first { it in ancestors1 }
        }

        /** The superclass chain of [type] from itself up to Object, or null for an interface. */
        private fun ancestors(type: String): List<String>? = generateSequence(type) { current ->
            if (current == OBJECT) {
                null
            } else {
                ClassReader(classBytes(current) ?: error("Recomputing stack maps needs $current, which is nowhere to be found")).superName
            }
        }.toList().takeUnless { type != OBJECT && isInterface(type) }

        private fun isInterface(type: String) = classBytes(type)?.let { ClassReader(it).access and Opcodes.ACC_INTERFACE != 0 } == true
    }
    ClassReader(bytes).accept(writer, ClassReader.SKIP_FRAMES)
    return writer.toByteArray()
}

private const val OBJECT = "java/lang/Object"
