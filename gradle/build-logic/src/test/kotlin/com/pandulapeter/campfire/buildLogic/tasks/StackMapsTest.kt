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

import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Label
import org.objectweb.asm.Opcodes
import java.io.File
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StackMapsTest {

    private val directory = createTempDirectory("stack-maps").toFile()

    @AfterTest
    fun deleteDirectory() {
        directory.deleteRecursively()
    }

    @Test
    fun `a class with a branch and no stack map is refused`() {
        val broken = brokenClasses(listOf(jarOf(branchingClass())))
        assertEquals(1, broken.size)
        assertTrue(broken.single().startsWith("$CLASS_NAME: java.lang.VerifyError"), broken.single())
    }

    @Test
    fun `recomputed stack maps make the class verify`() {
        val jar = jarOf(branchingClass())
        assertEquals(listOf(CLASS_NAME), recomputeStackMaps(jar, listOf(CLASS_NAME)))
        assertEquals(emptyList(), brokenClasses(listOf(jar)))
    }

    @Test
    fun `a class the jar does not hold is left alone`() {
        val jar = jarOf(branchingClass())
        assertEquals(emptyList(), recomputeStackMaps(jar, listOf("com.example.Elsewhere")))
        assertEquals(1, brokenClasses(listOf(jar)).size)
    }

    @Test
    fun `a merge of two classes is typed as the closest class they share`() {
        val repaired = recomputeStackMaps(mergingClass()) { name ->
            ClassLoader.getSystemResourceAsStream("$name.class")?.use { it.readBytes() }
        }
        assertEquals(emptyList(), brokenClasses(listOf(jarOf(repaired))))
    }

    /** `static int pick(boolean b) { return b ? 1 : 0; }`, written without the stack map its branch target needs. */
    private fun branchingClass() = classWith { writer ->
        val method = writer.visitMethod(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, "pick", "(Z)I", null, null)
        val otherwise = Label()
        method.visitCode()
        method.visitVarInsn(Opcodes.ILOAD, 0)
        method.visitJumpInsn(Opcodes.IFEQ, otherwise)
        method.visitInsn(Opcodes.ICONST_1)
        method.visitInsn(Opcodes.IRETURN)
        method.visitLabel(otherwise)
        method.visitInsn(Opcodes.ICONST_0)
        method.visitInsn(Opcodes.IRETURN)
        method.visitMaxs(1, 1)
        method.visitEnd()
    }

    /** `static Number pick(boolean b) { Number n = b ? Integer.valueOf(1) : Long.valueOf(0); return n; }`, unframed. */
    private fun mergingClass() = classWith { writer ->
        val method = writer.visitMethod(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, "pick", "(Z)Ljava/lang/Number;", null, null)
        val otherwise = Label()
        val merge = Label()
        method.visitCode()
        method.visitVarInsn(Opcodes.ILOAD, 0)
        method.visitJumpInsn(Opcodes.IFEQ, otherwise)
        method.visitInsn(Opcodes.ICONST_1)
        method.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Integer", "valueOf", "(I)Ljava/lang/Integer;", false)
        method.visitJumpInsn(Opcodes.GOTO, merge)
        method.visitLabel(otherwise)
        method.visitInsn(Opcodes.LCONST_0)
        method.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Long", "valueOf", "(J)Ljava/lang/Long;", false)
        method.visitLabel(merge)
        method.visitInsn(Opcodes.ARETURN)
        method.visitMaxs(2, 1)
        method.visitEnd()
    }

    private fun classWith(body: (ClassWriter) -> Unit): ByteArray {
        val writer = ClassWriter(0)
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, CLASS_NAME.replace('.', '/'), null, "java/lang/Object", null)
        body(writer)
        writer.visitEnd()
        return writer.toByteArray()
    }

    private fun jarOf(bytes: ByteArray) = File(directory, "classes.jar").also { jar ->
        JarOutputStream(jar.outputStream()).use { output ->
            output.putNextEntry(JarEntry("${CLASS_NAME.replace('.', '/')}.class"))
            output.write(bytes)
            output.closeEntry()
        }
    }

    private companion object {
        const val CLASS_NAME = "com.pandulapeter.campfire.buildLogic.tasks.StackMapFixture"
    }
}
