package com.localbypass.app.vpn

import android.content.Context
import com.localbypass.app.net.TlsProbe
import com.localbypass.app.state.AppLog
import com.localbypass.app.state.AppState
import com.localbypass.app.state.Status
import com.localbypass.app.state.trNow
import com.localbypass.app.util.ByeArgs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

object Autopick {
    val HOSTS = listOf(
        "youtu.be", "youtube.com", "i.ytimg.com", "i9.ytimg.com", "yt3.ggpht.com",
        "yt4.ggpht.com", "googleapis.com", "jnn-pa.googleapis.com", "googleusercontent.com",
        "signaler-pa.youtube.com", "youtubei.googleapis.com", "manifest.googlevideo.com",
        "yt3.googleusercontent.com",
        "rr1---sn-4axm-n8vs.googlevideo.com", "rr1---sn-gvnuxaxjvh-o8ge.googlevideo.com",
        "rr1---sn-ug5onuxaxjvh-p3ul.googlevideo.com", "rr1---sn-ug5onuxaxjvh-n8v6.googlevideo.com",
        "rr4---sn-q4flrnsl.googlevideo.com", "rr10---sn-gvnuxaxjvh-304z.googlevideo.com",
        "rr14---sn-n8v7kn7r.googlevideo.com", "rr16---sn-axq7sn76.googlevideo.com",
        "rr1---sn-8ph2xajvh-5xge.googlevideo.com", "rr1---sn-gvnuxaxjvh-5gie.googlevideo.com",
        "rr12---sn-gvnuxaxjvh-bvwz.googlevideo.com", "rr5---sn-n8v7knez.googlevideo.com",
        "rr1---sn-u5uuxaxjvhg0-ocje.googlevideo.com", "rr2---sn-q4fl6ndl.googlevideo.com",
        "rr5---sn-gvnuxaxjvh-n8vk.googlevideo.com", "rr4---sn-jvhnu5g-c35d.googlevideo.com",
        "rr1---sn-q4fl6n6y.googlevideo.com", "rr2---sn-hgn7ynek.googlevideo.com",
        "rr1---sn-xguxaxjvh-gufl.googlevideo.com",
        "dis.gd", "discord.co", "discord.gg", "discord.app", "discord.com", "discord.dev",
        "discord.new", "discord.gift", "discord.gifts", "discord.media", "discord.store",
        "discord.design", "discordapp.com", "discordcdn.com", "discordsez.com", "discordsays.com",
        "discordmerch.com", "discordpartygames.com", "discordactivities.com",
        "stable.dl2.discordapp.net", "discord-attachments-uploads-prd.storage.googleapis.com",
        "cloudflare.net", "cloudflare.com", "cloudflarecn.net", "cloudflare-ech.com",
        "snapchat.com", "snap.com", "linkedin.com", "facebook.com", "fb.com", "fb.me",
        "fbcdn.net", "messenger.com", "meta.com", "instagram.com", "static.cdninstagram.com",
        "proton.me", "medium.com", "x.com", "twitter.com", "soundcloud.com"
    )

    enum class Group { YOUTUBE, CLOUDFLARE, DISCORD, OTHER }

    fun hostsFor(groups: Set<Group>): List<String> = HOSTS.filter { groupOf(it) in groups }
    fun totalChecks(groups: Set<Group>): Int = hostsFor(groups).size * RUNS
    val TOTAL_CHECKS: Int = HOSTS.size * RUNS

    private fun groupOf(host: String): Group = when {
        host == "dis.gd" || "discord" in host -> Group.DISCORD
        "cloudflare" in host -> Group.CLOUDFLARE
        "youtu" in host || "ytimg" in host || "ggpht" in host ||
                "googleapis" in host || "googleusercontent" in host || "googlevideo" in host -> Group.YOUTUBE
        else -> Group.OTHER
    }

    const val RUNS = 2
    const val CANARY_ATTEMPTS = 3
    private const val QUICK_MIN_OK_PERCENT = 90
    private const val QUICK_PATIENCE = 30
    /** Lowest success rate that is still considered usable when nothing meets the threshold. */
    private const val MIN_FALLBACK_PERCENT = 40

    private const val HOST_TIMEOUT_MS = 3000
    private const val PROXY_READY_MS = 5000L
    private const val PROXY_POLL_MS = 50L
    private const val PROCESS_EXIT_MS = 5000L
    private const val CHECK_CONCURRENCY = 16

    private const val DEFAULT_BUDGET_MS = 15 * 60_000L
    private const val FULL_BUDGET_MS = 60 * 60_000L

    data class Row(val id: String, val title: String, val ok: Int, val attempts: Int, val avgMs: Long)
    data class Progress(val index: Int, val total: Int, val name: String, val best: Row?, val elapsedMs: Long, val checks: Int = 0)
    data class Result(val best: Row?, val rows: List<Row>, val error: String?, val checks: Int = 0, val cancelled: Boolean = false, val elapsedMs: Long = 0L)
    private data class Candidate(val id: String, val title: String, val args: String)
    private class ProbeStartException : Exception()

    suspend fun run(
        context: Context,
        groups: Set<Group> = Group.entries.toSet(),
        fullScan: Boolean = false,
        minOkPercent: Int = 70,
        isCancelled: () -> Boolean = { false },
        onProgress: (Progress) -> Unit = {},
    ): Result {
        val startedAt = System.currentTimeMillis()
        val threshold = minOkPercent.coerceIn(1, 100)
        val hosts = hostsFor(groups)
        val total = hosts.size * RUNS
        if (hosts.isEmpty()) return fail(trNow("Выберите, что проверять.", "Choose what to check."), startedAt)

        val status = AppState.aether.value
        if (status != Status.OFF && status != Status.ERROR) return fail(trNow("Сначала выключите Aether.", "Turn off Aether first."), startedAt)
        // Даём процессу Aether до пяти секунд на завершение: пользователь мог только что нажать «выключить».
        var waited = 0
        while (ServiceSync.aetherProcessRunning(context) && waited < 20) {
            delay(250)
            waited++
        }
        if (ServiceSync.aetherProcessRunning(context)) return fail(trNow("Дождитесь полной остановки Aether.", "Wait until Aether stops completely."), startedAt)
        if (ServiceSync.otherVpnActive(context)) return fail(trNow("Выключите стороннее VPN.", "Turn off other VPNs."), startedAt)

        if (ProbeController.processRunning(context)) {
            withContext(NonCancellable) { ProbeController.stop(context); waitProbeExit(context) }
            if (ProbeController.processRunning(context)) return fail(trNow("Проверка уже идёт.", "A test is already running."), startedAt)
        }

        val candidates = candidates().filter { ByeArgs.parse(it.args)?.isNotEmpty() == true }
        if (candidates.isEmpty()) return fail(trNow("Нет доступных конфигураций.", "No configurations available."), startedAt)

        val budget = if (fullScan) FULL_BUDGET_MS else DEFAULT_BUDGET_MS
        val rows = mutableListOf<Row>()
        var best: Row? = null
        var error: String? = null
        var cancelled = false
        var sinceImprove = 0

        try {
            for ((index, candidate) in candidates.withIndex()) {
                if (isCancelled()) { cancelled = true; break }
                val elapsed = System.currentTimeMillis() - startedAt
                if (elapsed >= budget) {
                    if (best == null) error = trNow("Время подбора истекло.", "Picking timed out.")
                    break
                }

                onProgress(Progress(index + 1, candidates.size, candidate.title, best, elapsed, total))
                val row = probe(context, candidate, budget - elapsed, hosts, total) ?: continue
                rows += row
                if (row.ok > 0 && (best == null || isBetter(row, best))) {
                    best = row
                    sinceImprove = 0
                } else {
                    sinceImprove++
                }
                if (!fullScan) {
                    if (row.ok * 100 >= total * maxOf(threshold, QUICK_MIN_OK_PERCENT)) break
                    if (best != null && best.ok * 100 >= total * threshold && sinceImprove >= QUICK_PATIENCE) break
                }
            }
        } catch (_: ProbeStartException) {
            error = trNow("Не удалось запустить проверку.", "Could not start the test.")
        } finally {
            withContext(NonCancellable) { ProbeController.stop(context); waitProbeExit(context) }
        }

        // The best row is applied when it reaches the requested threshold. If the
        // network is so restricted that nothing reaches it, the best available
        // row is still applied (and favorited) as long as it opened a usable
        // share of the checks, so the user is never left without a selection.
        val meetsThreshold = best != null && best.ok * 100 >= total * threshold
        val chosen = when {
            best == null -> null
            meetsThreshold -> best
            best.ok > 0 && best.ok * 100 >= total * MIN_FALLBACK_PERCENT -> best
            else -> null
        }
        if (best != null && chosen == null) {
            error = trNow(
                "Лучшая конфигурация (${best.title}) открыла только ${best.ok} из $total.",
                "Best config (${best.title}) opened only ${best.ok} of $total."
            )
        }
        if (chosen != null) {
            val percent = if (total > 0) chosen.ok * 100 / total else 0
            AppState.setPreset(chosen.id)
            AppState.toggleFavorite(chosen.id, force = true)
            AppState.postMessage(
                if (meetsThreshold) {
                    trNow(
                        "Лучший конфиг «${chosen.title}» ($percent%) применён и добавлен в избранное",
                        "Best config \"${chosen.title}\" ($percent%) applied and added to favorites"
                    )
                } else {
                    trNow(
                        "Лучший из доступных «${chosen.title}» открыл $percent% проверок. Применён и добавлен в избранное.",
                        "Best available config \"${chosen.title}\" opened $percent% of checks. Applied and added to favorites."
                    )
                }
            )
            AppLog.i(
                "Autopick",
                "Выбран ${chosen.id} (${chosen.title}): ${chosen.ok}/$total, ${chosen.avgMs} мс"
            )
        }
        if (chosen == null && best == null && error == null && !cancelled) error = trNow("Ни одна конфигурация не открыла сайты.", "No configuration opened the sites.")
        return Result(chosen, rows, error, total, cancelled, System.currentTimeMillis() - startedAt)
    }

    private suspend fun probe(context: Context, candidate: Candidate, remainingMs: Long, hosts: List<String>, total: Int): Row? {
        if (ProbeController.processRunning(context)) {
            withContext(NonCancellable) { ProbeController.stop(context); waitProbeExit(context) }
            if (ProbeController.processRunning(context)) return Row(candidate.id, candidate.title, 0, 0, 0L)
        }
        if (!ProbeController.start(context, candidate.args)) throw ProbeStartException()

        try {
            val readyMs = minOf(PROXY_READY_MS, remainingMs).coerceAtLeast(300L)
            if (!waitProxyReady(context, readyMs)) return Row(candidate.id, candidate.title, 0, 0, 0L)

            // Full check plan: every host RUNS times. The canary probes the first
            // few entries and, on success, those attempts are removed from the
            // plan so the totals still add up (checked <= total, ok <= total).
            val attempts = ArrayList<String>(total)
            repeat(RUNS) { attempts += hosts }

            var canaryMs: Long? = null
            var canaryChecks = 0
            for (i in 0 until minOf(CANARY_ATTEMPTS, attempts.size)) {
                canaryChecks++
                canaryMs = withContext(Dispatchers.IO) {
                    TlsProbe.check(attempts[i], ProbeController.port, HOST_TIMEOUT_MS)
                }
                if (canaryMs != null) break
            }
            if (canaryMs == null) return Row(candidate.id, candidate.title, 0, canaryChecks, 0L)

            val cMs = canaryMs!!
            val rest = attempts.drop(canaryChecks)

            val okTimes = ArrayList<Long>(total)
            okTimes += cMs

            var failed = 0
            var checked = canaryChecks
            var aborted = false

            coroutineScope {
                for (chunk in rest.chunked(CHECK_CONCURRENCY)) {
                    val times = chunk.map { host -> async(Dispatchers.IO) { TlsProbe.check(host, ProbeController.port, HOST_TIMEOUT_MS) } }.awaitAll()
                    for (ms in times) {
                        checked++
                        if (ms != null) okTimes += ms else failed++
                    }
                    if (checked >= CHECK_CONCURRENCY * 3 && failed * 100 > checked * 60) { aborted = true; break }
                }
            }
            if (aborted) return Row(candidate.id, candidate.title, 0, checked, 0L)

            val ok = okTimes.size
            return Row(candidate.id, candidate.title, ok, total, okTimes.sum() / ok)
        } finally {
            withContext(NonCancellable) { ProbeController.stop(context); waitProbeExit(context) }
        }
    }

    private suspend fun waitProxyReady(context: Context, timeoutMs: Long): Boolean {
        val startedAt = System.currentTimeMillis()
        val end = startedAt + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (withContext(Dispatchers.IO) { TlsProbe.socksReady(ProbeController.port, 250) }) return true
            if (System.currentTimeMillis() - startedAt > 1200 && !ProbeController.processRunning(context)) return false
            delay(PROXY_POLL_MS)
        }
        return withContext(Dispatchers.IO) { TlsProbe.socksReady(ProbeController.port, 250) }
    }

    private suspend fun waitProbeExit(context: Context) {
        delay(100)
        if (!ProbeController.processRunning(context)) return
        val end = System.currentTimeMillis() + PROCESS_EXIT_MS
        while (System.currentTimeMillis() < end) {
            if (!ProbeController.processRunning(context)) return
            delay(80)
        }
    }

    private fun candidates(): List<Candidate> {
        val builtins = AetherPresets.builtin
        val customs = AppState.customConfigs.value
        val seen = HashSet<String>()
        val out = ArrayList<Candidate>()
        fun add(id: String, title: String, args: String) {
            val key = args.trim()
            if (key.isEmpty() || !seen.add(key)) return
            out += Candidate(id, title, key)
        }
        val current = AetherPresets.resolve(AppState.aetherPreset.value, customs)
        add(current.id, current.title, current.args)
        val favorites = AppState.favorites.value
        if (favorites.isNotEmpty()) {
            for (b in builtins) if (b.id in favorites) add(b.id, b.name, b.args)
            for (u in customs) {
                val id = AetherPresets.CUSTOM_PREFIX + u.name
                if (id in favorites) add(id, u.name, u.args)
            }
        }
        for (u in customs) add(AetherPresets.CUSTOM_PREFIX + u.name, u.name, u.args)
        for (b in builtins) add(b.id, b.name, b.args)
        return out
    }

    private fun isBetter(a: Row, b: Row): Boolean = a.ok > b.ok || (a.ok == b.ok && a.avgMs < b.avgMs)
    private fun fail(message: String, startedAt: Long) = Result(null, emptyList(), message, elapsedMs = System.currentTimeMillis() - startedAt)
}