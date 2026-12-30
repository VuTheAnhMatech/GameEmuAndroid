package com.vutheanh.gameemuandroid.domain.model

import com.vutheanh.gameemuandroid.core.model.Console

internal data class GameCheat(
    val name: String,
    val type: CheatType,
    val code: String,
    val enabled: Boolean
)

internal enum class CheatType(val system: Console, val example: String) {
    CodeBreaker(Console.GBA, "82001000 0001"),
    NesGenie(Console.NES, "AAAAAA"),
    Rocky(Console.NES, "12345678"),
    SnesGenie(Console.SNES, "DF47-0915"),
    SnesReplay(Console.SNES, "7E004201"),
    GenesisGenie(Console.GENESIS, "ABCD-EFGH"),
    GenesisReplay(Console.GENESIS, "FF0100:0001"),
    GbGenie(Console.GB, "000-00F-000"),
    GbShark(Console.GB, "010100C0"),
    DsReplay(Console.DS, "02001000 00000001"),
    N64Shark(Console.N64, "80001000 0001");

    fun normalize(text: String): String? {
        if (text.length !in 1..2048) return null
        val result = mutableListOf<String>()
        for (raw in text.uppercase().split('\n', '+', ';')) {
            if (raw.isBlank()) continue
            val line = raw.filterNot(Char::isWhitespace)
            val plain = when (this) {
                GbGenie, SnesGenie, GenesisGenie -> line.replace("-", "")
                GenesisReplay, SnesReplay -> line.replace(":", "")
                else -> line
            }
            val alphabet = when (this) {
                NesGenie -> "APZLGITYEOXUKSVN"
                GenesisGenie -> "ABCDEFGHJKLMNPRSTVWXYZ0123456789"
                else -> "0123456789ABCDEF"
            }
            if (plain.any { it !in alphabet }) return null
            val n = plain.length
            val valid = when (this) {
                NesGenie -> n in setOf(6, 8) && (plain[2] in "EOXUKSVN") == (n == 8)
                GbGenie -> n == 6 || n == 9
                GbShark -> n == 8 && plain.startsWith("01")
                GenesisReplay -> n == 10
                CodeBreaker -> n == 12 && plain[1] in "236" && when (plain[0]) {
                    '3' -> plain.substring(8, 10) == "00"
                    '8' -> plain[7].digitToInt(16) % 2 == 0
                    else -> false
                }
                DsReplay -> n == 16 && plain.substring(1, 8).toInt(16) in 0x02000000..0x023fffff &&
                    when (plain[0]) {
                        '0' -> plain[7].digitToInt(16) % 4 == 0
                        '1' -> plain[7].digitToInt(16) % 2 == 0 && plain.substring(8, 12) == "0000"
                        '2' -> plain.substring(8, 14) == "000000"
                        else -> false
                    }
                N64Shark -> n == 12 && plain[2] in '0'..'7' && when (plain.take(2)) {
                    "80" -> plain.substring(8, 10) == "00"
                    "81" -> plain[7].digitToInt(16) % 2 == 0
                    else -> false
                }
                else -> n == 8
            }
            if (!valid || result.size >= MAX_LINES) return null
            result += when (this) {
                GbGenie -> plain.chunked(3).joinToString("-")
                SnesGenie, GenesisGenie -> plain.chunked(4).joinToString("-")
                GenesisReplay -> plain.take(6) + ":" + plain.drop(6)
                CodeBreaker, DsReplay, N64Shark -> plain.take(8) + " " + plain.drop(8)
                else -> plain
            }
        }
        return result.takeIf { it.isNotEmpty() }?.joinToString("\n")
    }

    companion object {
        const val MAX_LINES = 64
        fun forSystem(system: Console) = entries.filter { it.system == system }
    }
}
