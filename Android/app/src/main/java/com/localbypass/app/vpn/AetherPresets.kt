package com.localbypass.app.vpn

import com.localbypass.app.state.AppState
import com.localbypass.app.state.trNow

/** Встроенная конфигурация: строка аргументов ByeDPI из proxytest_strategies.list (ByeByeDPI). */
data class BuiltinConfig(val id: String, val name: String, val description: String, val args: String)

/** Пользовательская конфигурация, сохранённая из текущих параметров. */
data class UserConfig(val name: String, val args: String)

/** Итог выбора: какие аргументы пойдут в ByeDPI. */
data class ResolvedConfig(val id: String, val title: String, val args: String)

object AetherPresets {
    const val DEFAULT_ID = "b1"
    const val CUSTOM_PREFIX = "custom:"
    const val MAX_CUSTOM = 10

    /**
     * Полный каталог: проверенные вручную наборы, затем 200 расширенных стратегий.
     * Список собирается один раз на язык: названия зависят от языка, а пересобирать
     * 224 элемента при каждой перерисовке списка слишком дорого.
     */
    private var cachedLanguage: String? = null
    private var cachedBuiltin: List<BuiltinConfig> = emptyList()

    val builtin: List<BuiltinConfig>
        get() {
            val language = AppState.language.value
            if (cachedLanguage != language) {
                cachedBuiltin = curated + ExtraStrategies.all
                cachedLanguage = language
            }
            return cachedBuiltin
        }

    /** Базовые конфигурации с ручными названиями и описаниями. */
    private val curated: List<BuiltinConfig> get() = listOf(
        BuiltinConfig("b1", trNow("Дробление и disorder", "Split and disorder"),
            trNow("Классический набор: разбиение и отправка частей не по порядку. Хороший старт.", "Classic set: split and out-of-order sending. A good start."),
            "-d1 -s1+s -d3+s -s6+s -d9+s -s12+s -d15+s -s20+s -d25+s -s30+s -a1"),
        BuiltinConfig("b2", trNow("OOB и дробление", "OOB and split"),
            trNow("Внеполосные байты плюс дробление. Попробуйте, если первая не помогает.", "Out-of-band bytes plus split. Try it if the first one does not help."),
            "-o1 -d1 -a1 -At,r,s -s1 -d1 -s5+s -s10+s -s15+s -s20+s -r1+s -S -a1"),
        BuiltinConfig("b3", trNow("Минимальная", "Minimal"),
            trNow("Меньше вмешательства. Для нестабильных сетей и слабого канала.", "Less interference. For unstable networks and weak signal."),
            "-d1 -s4 -d8 -s1+s -d5+s -s10+s -d20+s -a1"),
        BuiltinConfig("b4", trNow("Только дробление", "Split only"),
            trNow("Один вид разбиения без disorder. Мягче, чем первая.", "One split type without disorder. Gentler than the first."),
            "-d1 -s1+s -s3+s -s6+s -s9+s -s12+s -s15+s -s20+s -s30+s -a1"),
        BuiltinConfig("b5", trNow("OOB, короткая", "OOB, short"),
            trNow("Короткий набор OOB с TLS-режимом. Быстро проверяется.", "Short OOB set with TLS mode. Quick to test."),
            "-o1 -a1 -At,r,s -d1 -a1"),
        BuiltinConfig("b6", trNow("Fake и TTL", "Fake and TTL"),
            trNow("Подмена пакета с малым TTL. Может помочь там, где дробление не работает.", "Packet spoofing with a low TTL. May help where splitting does not."),
            "-d1 -s1+s -r1+s -f-1 -t8 -a1"),
        BuiltinConfig("b7", trNow("Смешанная OOB", "Mixed OOB"),
            trNow("OOB и разбиение TLS в короткой записи.", "OOB and TLS split in a short record."),
            "-o1 -d1 -r1+s -S -s1+s -d3+s -a1"),
        BuiltinConfig("b8", trNow("Лёгкая TLS-разбивка", "Light TLS split"),
            trNow("Разбивает только первые пакеты, остальное не трогает.", "Splits only the first packets, leaves the rest alone."),
            "-s1 -d3+s -a1 -At -r1+s -a1"),
        BuiltinConfig("b9", trNow("OOB и tlsrec", "OOB and tlsrec"),
            trNow("Короткий набор с OOB и разбиением записей TLS.", "Short set with OOB and TLS record split."),
            "-d1+s -o2 -s5 -r5 -a1"),
        BuiltinConfig("b10", trNow("Длинная форма: fake и ttl", "Long form: fake and ttl"),
            trNow("Те же приёмы, записанные длинными ключами --fake, --ttl, --split, --disorder.", "The same methods written with long flags --fake, --ttl, --split, --disorder."),
            "--fake -1 --ttl 8 --split 1+s --disorder 3+s -a1"),
        BuiltinConfig("b11", trNow("Разбиение в позициях 7 и 23", "Split at positions 7 and 23"),
            trNow("Разбиение в двух позициях, вторая часть отправляется первой.", "Split at two positions, the second part is sent first."),
            "--split 7 --disorder 23 -a1"),
        BuiltinConfig("b12", trNow("Fake на 7 байте", "Fake on byte 7"),
            trNow("Поддельный пакет перед первым куском запроса.", "Fake packet before the first chunk of the request."),
            "--fake 7 -a1"),
        BuiltinConfig("b13", trNow("Disorder и fake -1", "Disorder and fake -1"),
            trNow("Сочетание disorder и подделки пакета. Может требовать прав, зависит от устройства.", "Disorder combined with packet spoofing. May need permissions, depends on the device."),
            "--disorder 1 --fake -1 -a1"),
        BuiltinConfig("b14", trNow("Fake с TTL 10", "Fake with TTL 10"),
            trNow("Подделка пакета с TTL 10.", "Packet spoofing with TTL 10."),
            "--fake -1 --ttl 10 -a1"),
        BuiltinConfig("b15", trNow("Дробление и отправка не по порядку, 2 части", "Split and out-of-order sending, 2 parts"),
            trNow("Два разбиения и отправка части не по порядку.", "Two splits and a part sent out of order."),
            "-d2 -s1+s -d5+s -s12+s -a1"),
        BuiltinConfig("b16", trNow("Разбиение в позициях 2 и 8", "Split at positions 2 and 8"),
            trNow("Короткое разбиение в начале запроса.", "Short split at the start of the request."),
            "-s2 -d4+s -s8+s -a1"),
        BuiltinConfig("b17", trNow("OOB и разбиение в позиции 2", "OOB and split at position 2"),
            trNow("Внеполосный байт и разбиение с отправкой не по порядку.", "Out-of-band byte and split sent out of order."),
            "-o2 -s1+s -At,r,s -a1"),
        BuiltinConfig("b18", trNow("OOB с disorder", "OOB with disorder"),
            trNow("Внеполосный байт плюс отправка частей не по порядку.", "Out-of-band byte plus parts sent out of order."),
            "-d1 -o1 -s6+s -a1"),
        BuiltinConfig("b19", trNow("Fake с TTL 6", "Fake with TTL 6"),
            trNow("Подделка пакета с TTL 6 и разбиение.", "Packet spoofing with TTL 6 and a split."),
            "-f5 -d1 -t6 -a1"),
        BuiltinConfig("b20", trNow("TLS-записи и disorder", "TLS records and disorder"),
            trNow("Разбиение записей TLS и отправка не по порядку.", "TLS record split and out-of-order sending."),
            "-r1+s -s2+s -d4+s -a1"),
        BuiltinConfig("b21", trNow("Fake с TTL 10 и split", "Fake with TTL 10 and split"),
            trNow("Подделка пакета с TTL 10 и разбиение в начале.", "Packet spoofing with TTL 10 and a split at the start."),
            "-d1 -s1+s -f-1 -t10 -a1"),
        BuiltinConfig("b22", trNow("Смешанная с S и disorder", "Mixed with S and disorder"),
            trNow("Режим S и отправка частей не по порядку.", "S mode and out-of-order sending of parts."),
            "-S -d3+s -s9+s -a1"),
        BuiltinConfig("b23", trNow("OOB, tlsrec и disorder", "OOB, tlsrec and disorder"),
            trNow("Внеполосный байт, разбиение записей TLS и отправка не по порядку.", "Out-of-band byte, TLS record split and out-of-order sending."),
            "-o1 -d2 -r3+s -a1"),
        BuiltinConfig("b24", trNow("Разбиение в позиции 3 с OOB в TLS", "Split at position 3 with OOB in TLS"),
            trNow("Разбиение в третьей позиции и внеполосный байт в TLS-режиме.", "Split at the third position and an out-of-band byte in TLS mode."),
            "-d1 -s3 -At,r,s -a1")
    )

    /** Теги выводятся из флагов строки: видно, какие приёмы используются. */
    fun tagsOf(args: String): Set<String> {
        val tags = mutableSetOf<String>()
        for (t in args.split(Regex("\\s+"))) {
            when {
                t == "--split" || (t.startsWith("-s") && numericAt(t, 2)) -> tags += "split"
                t == "--disorder" || (t.startsWith("-d") && numericAt(t, 2)) -> tags += "disorder"
                t == "--oob" || t == "--disoob" ||
                    (t.startsWith("-o") && numericAt(t, 2)) ||
                    (t.startsWith("-q") && numericAt(t, 2)) -> tags += "oob"
                t == "--fake" || t == "--fake-offset" || t == "-S" || t == "--md5sig" ||
                    (t.startsWith("-f") && numericAt(t, 2)) ||
                    (t.startsWith("-O") && t.length > 2) -> tags += "fake"
                t == "--ttl" || t == "-t" || (t.startsWith("-t") && numericAt(t, 2)) -> tags += "ttl"
                t == "--tlsrec" || (t.startsWith("-r") && numericAt(t, 2)) -> tags += "tlsrec"
            }
        }
        return tags
    }

    /** true, если в позиции [at] стоит цифра: -s1, -d3+s, -f-1. */
    private fun numericAt(token: String, at: Int): Boolean =
        token.length > at && (token[at].isDigit() || token[at] == '-')

    val allTags = listOf("split", "disorder", "oob", "fake", "ttl", "tlsrec")

    fun resolve(id: String, customs: List<UserConfig>): ResolvedConfig {
        if (id.startsWith(CUSTOM_PREFIX)) {
            val name = id.removePrefix(CUSTOM_PREFIX)
            customs.firstOrNull { it.name == name }?.let { return ResolvedConfig(id, it.name, it.args) }
        }
        val b = builtin.firstOrNull { it.id == id } ?: builtin.first()
        return ResolvedConfig(b.id, b.name, b.args)
    }

    /** Следующая встроенная конфигурация по кругу. */
    fun nextBuiltinId(current: String): String {
        val i = builtin.indexOfFirst { it.id == current }
        return builtin[(i + 1 + builtin.size) % builtin.size].id
    }
}
