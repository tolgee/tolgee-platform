package io.tolgee.fixtures

import sun.misc.Unsafe
import java.util.concurrent.ThreadLocalRandom

/** Also fixes `kotlin.random.Random`, which delegates to [ThreadLocalRandom] on the JVM. */
fun <T> withFixedThreadLocalRandomState(fn: () -> T): T {
  ThreadLocalRandom.current()
  val thread = Thread.currentThread()
  val originalSeed = unsafe.getLong(thread, seedOffset)
  unsafe.putLong(thread, seedOffset, 42L)
  try {
    return fn()
  } finally {
    unsafe.putLong(thread, seedOffset, originalSeed)
  }
}

private val unsafe: Unsafe =
  Unsafe::class.java
    .getDeclaredField("theUnsafe")
    .apply { isAccessible = true }
    .get(null) as Unsafe

@Suppress("DEPRECATION")
private val seedOffset = unsafe.objectFieldOffset(Thread::class.java.getDeclaredField("threadLocalRandomSeed"))
