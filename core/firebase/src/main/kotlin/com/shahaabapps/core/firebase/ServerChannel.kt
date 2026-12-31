package com.shahaabapps.core.firebase

import io.grpc.ForwardingChannelBuilder
import io.grpc.ManagedChannel
import io.grpc.ManagedChannelBuilder
import io.grpc.ManagedChannelProvider
import io.grpc.ManagedChannelRegistry
import io.grpc.okhttp.OkHttpChannelBuilder
import java.lang.ref.WeakReference
import java.net.InetSocketAddress
import java.net.SocketAddress

/**
 * The connection under Firestore. After each failed try it waits longer before the next one, and
 * Firestore has no way to cut that short. gRPC does ([ManagedChannel.resetConnectBackoff]), so the
 * connection Firestore makes is remembered here. It is made exactly as it was, by the same OkHttp builder.
 */
object ServerChannel {
    @Volatile private var made: WeakReference<ManagedChannel>? = null

    /** Call once, before Firebase is used. If gRPC won't have it, everything works as it did without. */
    fun install() {
        runCatching { ManagedChannelRegistry.getDefaultRegistry().register(Remembering()) }
    }

    /** Ends the wait before the next try to connect. False when there is no connection to do it on. */
    internal fun connectNow(): Boolean {
        val channel = made?.get()?.takeUnless { it.isShutdown } ?: return false
        return runCatching { channel.resetConnectBackoff() }.isSuccess
    }

    private class Remembering : ManagedChannelProvider() {
        override fun isAvailable() = true
        override fun priority() = ABOVE_THE_USUAL
        override fun getSupportedSocketAddressTypes(): Collection<Class<out SocketAddress>> =
            listOf(InetSocketAddress::class.java)
        override fun builderForAddress(name: String, port: Int): ManagedChannelBuilder<*> =
            Builder(OkHttpChannelBuilder.forAddress(name, port))
        override fun builderForTarget(target: String): ManagedChannelBuilder<*> = Builder(OkHttpChannelBuilder.forTarget(target))
    }

    private class Builder(private val usual: ManagedChannelBuilder<*>) : ForwardingChannelBuilder<Builder>() {
        override fun delegate(): ManagedChannelBuilder<*> = usual
        override fun build(): ManagedChannel = super.build().also { made = WeakReference(it) }
    }

    /** gRPC takes the provider with the highest priority, 0 to 10; OkHttp's own is 8 on Android. */
    private const val ABOVE_THE_USUAL = 10
}
