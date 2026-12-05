package com.localbypass.app.vpn

import com.localbypass.app.state.trNow

/**
 * Расширенный каталог стратегий ByeDPI (200 наборов).
 *
 * Названия собираются из самой строки аргументов: номер набора и применяемые приёмы.
 * Так название всегда совпадает с параметрами и переводится на русский и английский.
 * Сами строки аргументов не меняются — это готовые наборы для автоподбора и ручного выбора.
 */
object ExtraStrategies {

    private val ARGS: List<String> = """
        -s1 -d1 -r1+s -S -a1 -As
        -s1+s -d2+s -r1+s -S -a1 -As
        -d1 -d3+s -s6+s -d9+s -s12+s -d15+s -s20+s -d25+s -s30+s -d35+s -r1+s -S -a1 -As
        -s1 -q1 -Y -a2 -Art -f-1 -r1+s -a3 -Asn
        -d1+s -O1 -s29+s -t 5 -An -Ku -a5 -s443+s -d80+s -d443+s
        -o1 -d1 -a1 -At,r,s -s1 -d1 -s5+s -s10+s -s15+s -s20+s -r1+s -S -a1
        -f7 -O1 -s29+s --md5sig
        -s0+s -d1+s -s2+s -d3+s -r1+s -S -a1 -Asn
        -o1 -s2+s -d4+s -f-1 -t 4 -a1 -As
        -d1 -s3+s -d5+s -s7+s -r1+s -Ku -a2
        -s1 -d2 -o1 -r1+s -f-2 -a3 -At
        -o1+s -s3+s -d5+s -f-1 -a2 -Art
        -d1+s -s2+s -d4+s -s6+s -r1+s -a1 -Asn
        -s29+s -O1 -t 3 -a1 -As
        -f-1 -r1+s -s1+s -d3+s -S -a2
        -o2+s -d1+s -s4+s -r1+s -Ku -a1
        -s1+s -f-1 -t 5 -r1+s -a3 -At
        -d3+s -s6+s -d9+s -r1+s -S -a1
        -s0+s -o1+s -r1+s -f-1 -a1 -As
        -s1 -d1 -s5+s -s10+s -s15+s -s20+s -r1+s -S -a1 -As -s1 -d1 -s5+s -s10+s -s15+s -s20+s -S -a1
        -o1 -d1 -a1 -At,r,s -d1+s -s3+s -d5+s -r1+s -a2 -Asn
        -s1 -q1 -a1 -As -d1 -s2+s -d4+s -r1+s -a2 -Art
        -f-1 -s1+s -d2+s -o1 -r1+s -S -a1 -At,r,s
        -d1 -s1+s -o1+s -r1+s -t 4 -f-1 -a2 -As
        -s2 -d2 -o2 -r1+s -S -a1 -As
        -s3 -d3 -o3 -r1+s -S -a2 -Art
        -s1+s -o1+s -d1+s -r1+s -a1 -Asn
        -s2+s -o2+s -d2+s -r1+s -a2 -As
        -d1 -s2 -d3 -s4 -r1+s -S -a1 -As
        -d2 -s4 -d6 -s8 -r1+s -S -a1 -As
        -s1 -s3+s -s5+s -s7+s -s9+s -r1+s -a1 -As
        -d1 -d3+s -d5+s -d7+s -d9+s -r1+s -a1 -As
        -o1 -o3+s -o5+s -o7+s -o9+s -r1+s -a1 -As
        -f-1 -t 3 -s1+s -d2+s -r1+s -a1 -As
        -f-1 -t 4 -s1+s -d2+s -r1+s -a1 -As
        -f-1 -t 5 -s1+s -d2+s -r1+s -a1 -As
        -f-1 -t 6 -s1+s -d2+s -r1+s -a1 -As
        -f-1 -t 7 -s1+s -d2+s -r1+s -a1 -As
        -f-2 -t 4 -s2+s -d4+s -r1+s -a2 -Art
        -f-3 -t 5 -s3+s -d6+s -r1+s -a2 -Asn
        -f-1 -O1 -s1+s -d2+s -r1+s -a1 -As
        -f-1 -O2 -s1+s -d2+s -r1+s -a1 -As
        -f-2 -O1 -s2+s -d3+s -r1+s -a2 -Art
        -s1 -d1 -f-1 -t 4 -O1 -r1+s -S -a1 -As
        -s1+s -d1+s -f-1 -t 5 -O1 -r1+s -S -a1 -As
        -s0+s -f-1 -t 4 -r1+s -a1 -As
        -d0+s -f-1 -t 4 -r1+s -a1 -As
        -o0+s -f-1 -t 4 -r1+s -a1 -As
        -s1 -q1 -d1 -r1+s -S -a1 -As
        -s2 -q1 -d2 -r1+s -S -a1 -As
        -s1+s -q1 -d1+s -r1+s -S -a1 -As
        -s1 -q2 -d2 -r1+s -S -a2 -Art
        -s1 -Y -d1 -r1+s -S -a1 -As
        -s1+s -Y -d2+s -r1+s -S -a1 -As
        -d1 -Y -f-1 -t 4 -r1+s -a2 -Asn
        -o1 -Y -s2+s -d4+s -r1+s -a1 -As
        -s1 -d1 -r1+s -Ku -a1 -As
        -s1+s -d2+s -r1+s -Ku -a2 -Art
        -d1 -s3+s -d5+s -r1+s -Ku -a1 -Asn
        -o1 -s2+s -d3+s -r1+s -Ku -a3 -At
        -s1 -d1 -r1+s -S -Ku -f-1 -t 4 -a1 -As
        -s29+s -O1 -r1+s -S -a1 -As
        -s29+s -O2 -r1+s -S -a1 -As
        -d29+s -O1 -r1+s -S -a1 -As
        -o29+s -O1 -r1+s -S -a1 -As
        -s15+s -s29+s -O1 -t 4 -r1+s -a1 -As
        -d10+s -d29+s -O1 -t 5 -r1+s -a1 -As
        -f7 -O1 -s15+s -s29+s --md5sig -a1 -As
        -f5 -O1 -s20+s --md5sig -r1+s -a1 -As
        -f3 -O2 -s25+s --md5sig -r1+s -a2 -Art
        -s1+s -d2+s --md5sig -r1+s -S -a1 -As
        -o1+s -s3+s --md5sig -f-1 -t 4 -a1 -As
        -s1 -d1 -a1 -At,r,s -s2+s -d4+s -r1+s -a1 -As
        -o1 -s1 -a1 -At,r,s -d1+s -s3+s -r1+s -a2 -Art
        -d1 -o1 -a1 -At,r,s -f-1 -t 4 -s2+s -r1+s -a1 -Asn
        -s1 -d2 -o3 -a1 -At,r,s -s4+s -d5+s -r1+s -S -a1 -As
        -s1+s -d1+s -o1+s -a1 -At,r,s -f-1 -t 5 -r1+s -a2 -As
        -s1 -d1 -s2 -d2 -s3 -d3 -r1+s -S -a1 -As
        -s1+s -d1+s -s2+s -d2+s -s3+s -d3+s -r1+s -S -a1 -As
        -o1 -s2 -o3 -s4 -o5 -s6 -r1+s -S -a1 -As
        -o1+s -s2+s -o3+s -s4+s -o5+s -s6+s -r1+s -S -a1 -As
        -d1 -s5+s -d10+s -s15+s -d20+s -s25+s -r1+s -S -a1 -As
        -s1 -d5+s -s10+s -d15+s -s20+s -d25+s -r1+s -S -a1 -As
        -s2 -d4+s -s6+s -d8+s -s10+s -d12+s -r1+s -S -a1 -As
        -d2 -s4+s -d6+s -s8+s -d10+s -s12+s -r1+s -S -a1 -As
        -s1 -d1 -r1+s -r2+s -r3+s -S -a1 -As
        -s1+s -d2+s -r1+s -r2+s -S -a1 -As
        -o1 -d1 -r1+s -r2+s -f-1 -t 4 -a1 -As
        -s1 -d1 -f-1 -t 3 -r1+s -S -Ku -a1 -As -s2+s -d4+s -a1
        -o1+s -d2+s -f-1 -t 4 -O1 -r1+s -S -a2 -Art -s3+s -a1
        -s0+s -s1+s -s2+s -d3+s -r1+s -S -a1 -Asn
        -d0+s -d1+s -d2+s -s3+s -r1+s -S -a1 -As
        -o0+s -o1+s -o2+s -d3+s -r1+s -S -a1 -As
        -s1 -q1 -f-1 -t 4 -O1 -s2+s -d4+s -r1+s -a1 -As
        -s1 -Y -q1 -f-1 -t 5 -s1+s -d3+s -r1+s -a2 -Art
        -d1 -s2+s -o3+s -f-2 -t 4 -Ku -r1+s -a1 -Asn
        -s4+s -d8+s -o12+s -r1+s -S -a1 -As
        -d4+s -s8+s -o12+s -r1+s -S -a1 -As
        -s1 -d1 -o1 -f-1 -t 3 -O1 -Ku -Y -r1+s -S -a1 -At,r,s
        -s1+s -d2+s -o3+s -f-1 -t 5 -O1 -s29+s -r1+s -S -a1 -At,r,s
        -s1 -d2 -s4+s -d6+s -s8+s -d10+s -s12+s -d14+s -s16+s -d18+s -s20+s -r1+s -S -a1 -As -s1+s -d3+s -s5+s -d7+s -S -a1
        -o1 -d1 -s2+s -o3+s -d4+s -s5+s -o6+s -d7+s -s8+s -o9+s -d10+s -r1+s -S -a1 -At,r,s -f-1 -t 4 -s1+s -d2+s -a2 -Asn
        -f-1 -t 3 -O1 -s1+s -d2+s -s4+s -d6+s -s8+s -d10+s -s15+s -s20+s -s25+s -s29+s -r1+s -S -Ku -a1 -As -d1 -s3+s -a1
        -s0+s -d1+s -o2+s -s3+s -d4+s -o5+s -s6+s -d7+s -o8+s -s9+s -d10+s -r1+s -r2+s -S -a1 -At,r,s -f-2 -t 5 -a2 -Art
        -d1 -d3+s -s5+s -d7+s -s9+s -d11+s -s13+s -d15+s -s17+s -d19+s -s21+s -d23+s -s25+s -d27+s -s29+s -r1+s -S -a1 -As
        -s1 -q1 -f-1 -t 4 -O1 -s2+s -d4+s -s6+s -d8+s -s10+s -d12+s -s14+s -s16+s -r1+s -S -Ku -a1 -At,r,s -s1+s -d2+s -a2
        -o1+s -d2+s -s3+s -o4+s -d5+s -s6+s -o7+s -d8+s -s9+s -o10+s -r1+s -S -a1 -As -f-1 -t 3 -O2 -s15+s -s29+s -a1 -Asn
        -f7 -O1 -s1+s -d3+s -s6+s -d9+s -s12+s -d15+s -s18+s -d21+s -s24+s -s29+s --md5sig -r1+s -S -a1 -As -s2+s -d4+s -a1
        -s1 -d1 -o1 -a1 -At,r,s -f-1 -t 4 -s1+s -d2+s -s4+s -d6+s -s8+s -d10+s -r1+s -S -Ku -a2 -Art -o2+s -s3+s -d5+s -a1
        -d1+s -O1 -s5+s -d10+s -s15+s -s20+s -s25+s -s29+s -t 5 -An -Ku -a5 -s443+s -d80+s -d443+s -s80+s -s443+s -d53+s -An
        -s1 -d2 -s3 -d4 -s5 -d6 -s7 -d8 -s9 -d10 -s11 -d12 -s13 -d14 -s15 -r1+s -S -a1 -As -s1+s -d2+s -s3+s -d4+s -S -a1
        -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -s7+s -d8+s -s9+s -d10+s -s11+s -d12+s -s13+s -d14+s -s15+s -r1+s -S -a1 -As
        -o1 -s2 -o3 -s4 -o5 -s6 -o7 -s8 -o9 -s10 -o11 -s12 -o13 -s14 -o15 -r1+s -S -a1 -At,r,s -f-1 -t 4 -s1+s -d2+s -a2 -As
        -f-1 -t 3 -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -s7+s -d8+s -r1+s -S -a1 -As -f-2 -t 5 -O1 -s2+s -d4+s -s6+s -a2 -Art
        -f-1 -t 4 -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -s7+s -d8+s -r1+s -S -a1 -As -f-2 -t 6 -O1 -s2+s -d4+s -s6+s -a2 -Asn
        -f-1 -t 5 -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -s7+s -d8+s -r1+s -S -a1 -As -f-2 -t 7 -O1 -s2+s -d4+s -s6+s -a2 -Art
        -s1 -q1 -d1 -s3+s -d5+s -s7+s -d9+s -s11+s -d13+s -s15+s -d17+s -s19+s -r1+s -S -Ku -a1 -As -s2+s -d4+s -s6+s -a1
        -s1+s -q1 -d1+s -s3+s -d5+s -s7+s -d9+s -s11+s -d13+s -s15+s -d17+s -d19+s -r1+s -S -Ku -a1 -As -s2+s -d4+s -s6+s -a1
        -d1 -o1 -s1 -a1 -At,r,s -s1+s -d2+s -o3+s -s4+s -d5+s -o6+s -s7+s -d8+s -o9+s -r1+s -S -a2 -Asn -f-1 -t 4 -a1 -As
        -s0+s -s1+s -s2+s -s3+s -s4+s -s5+s -s6+s -s7+s -s8+s -s9+s -s10+s -r1+s -r2+s -S -a1 -As -d1+s -d3+s -d5+s -S -a1
        -d0+s -d1+s -d2+s -d3+s -d4+s -d5+s -d6+s -d7+s -d8+s -d9+s -d10+s -r1+s -r2+s -S -a1 -As -s1+s -s3+s -s5+s -S -a1
        -o0+s -o1+s -o2+s -o3+s -o4+s -o5+s -o6+s -o7+s -o8+s -o9+s -o10+s -r1+s -r2+s -S -a1 -As -d1+s -d3+s -d5+s -S -a1
        -f-1 -t 4 -O1 -s29+s -r1+s -S -a1 -As -f-1 -t 5 -O1 -s15+s -s29+s -r1+s -S -a2 -Art -s1+s -d2+s -s4+s -d6+s -S -a1
        -f-2 -t 4 -O2 -s29+s -r1+s -S -a1 -As -f-2 -t 6 -O2 -s15+s -s29+s -r1+s -S -a2 -Asn -s1+s -d2+s -s4+s -d6+s -S -a1
        -s1 -d1 -r1+s -S -Ku -f-1 -t 3 -O1 -a1 -At,r,s -s2+s -d4+s -s6+s -d8+s -s10+s -r1+s -S -Ku -a2 -Art -s3+s -d6+s -a1
        -s1+s -d1+s -r1+s -S -Ku -f-1 -t 4 -O1 -a1 -At,r,s -s2+s -d4+s -s6+s -d8+s -s10+s -r1+s -S -Ku -a2 -Asn -s3+s -d6+s -a1
        -d2 -s4+s -d6+s -s8+s -d10+s -s12+s -d14+s -s16+s -d18+s -s20+s -d22+s -s24+s -r1+s -S -a1 -As -o1+s -s3+s -d5+s -a1
        -s2 -d4+s -s6+s -d8+s -s10+s -s12+s -s14+s -s16+s -s18+s -s20+s -d22+s -s24+s -r1+s -S -a1 -As -o1+s -s3+s -d5+s -a1
        -f5 -O1 -s5+s -s10+s -s15+s -s20+s -s25+s -s29+s --md5sig -r1+s -S -a1 -As -d1+s -d3+s -d5+s -d7+s -S -a2 -Art
        -f3 -O2 -s4+s -s8+s -s12+s -s16+s -s20+s -s24+s -s29+s --md5sig -r1+s -S -a1 -As -d2+s -d4+s -d6+s -d8+s -S -a2 -Asn
        -s1 -d1 -s5+s -s10+s -s15+s -s20+s -s25+s -s30+s -s35+s -s40+s -r1+s -S -a1 -As -s1 -d1 -s5+s -s10+s -s15+s -s20+s -S -a1
        -d1 -s1 -d5+s -d10+s -d15+s -d20+s -d25+s -d30+s -d35+s -d40+s -r1+s -S -a1 -As -d1 -s1 -d5+s -d10+s -d15+s -d20+s -S -a1
        -o1 -d1 -o5+s -o10+s -o15+s -o20+s -o25+s -o30+s -o35+s -o40+s -r1+s -S -a1 -As -o1 -d1 -o5+s -o10+s -o15+s -o20+s -S -a1
        -s1 -q1 -Y -a1 -At,r,s -f-1 -t 4 -s1+s -d2+s -s4+s -d6+s -s8+s -d10+s -r1+s -S -a2 -Art -s2+s -d3+s -s5+s -a3 -Asn
        -s1+s -q1 -Y -a1 -At,r,s -f-1 -t 5 -s1+s -d2+s -s4+s -d6+s -s8+s -d10+s -r1+s -S -a2 -Asn -s2+s -d3+s -s5+s -a3 -Art
        -d1 -Y -f-1 -t 4 -O1 -s2+s -d4+s -s6+s -d8+s -s10+s -d12+s -r1+s -S -Ku -a1 -As -o1+s -s3+s -d5+s -s7+s -a2 -Art
        -o1 -Y -f-2 -t 5 -O1 -s2+s -d4+s -s6+s -d8+s -s10+s -d12+s -r1+s -S -Ku -a1 -As -d1+s -s3+s -d5+s -s7+s -a2 -Asn
        -s1 -d2 -o3 -f-1 -t 3 -O1 -Ku -r1+s -S -a1 -At,r,s -s1+s -d2+s -o3+s -s4+s -d5+s -o6+s -r1+s -S -a2 -Art -s2+s -a1
        -s1 -d2 -o3 -f-1 -t 4 -O1 -Ku -r1+s -S -a1 -At,r,s -s1+s -d2+s -o3+s -s4+s -d5+s -o6+s -r1+s -S -a2 -Asn -s2+s -a1
        -s1 -d2 -o3 -f-1 -t 5 -O1 -Ku -r1+s -S -a1 -At,r,s -s1+s -d2+s -o3+s -s4+s -d5+s -o6+s -r1+s -S -a2 -Art -s2+s -a1
        -s1+s -d1+s -s2+s -d2+s -s3+s -d3+s -s4+s -d4+s -s5+s -d5+s -s6+s -d6+s -r1+s -r2+s -S -a1 -As -f-1 -t 4 -O1 -a1
        -d1+s -s1+s -d2+s -s2+s -d3+s -s3+s -d4+s -s4+s -d5+s -s5+s -d6+s -s6+s -r1+s -r2+s -S -a1 -As -f-1 -t 4 -O1 -a1
        -o1+s -d1+s -o2+s -d2+s -o3+s -d3+s -o4+s -d4+s -o5+s -d5+s -o6+s -d6+s -r1+s -r2+s -S -a1 -As -f-1 -t 4 -O1 -a1
        -s3 -d6+s -s9+s -d12+s -s15+s -d18+s -s21+s -d24+s -s27+s -d30+s -r1+s -S -a1 -As -s1+s -d2+s -s3+s -d4+s -S -a1
        -d3 -s6+s -d9+s -s12+s -d15+s -s18+s -d21+s -s24+s -d27+s -s30+s -r1+s -S -a1 -As -d1+s -s2+s -d3+s -s4+s -S -a1
        -o3 -s6+s -o9+s -s12+s -o15+s -s18+s -o21+s -s24+s -o27+s -s30+s -r1+s -S -a1 -As -o1+s -s2+s -o3+s -s4+s -S -a1
        -f-1 -t 4 -s0+s -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -r1+s -S -Ku -a1 -At,r,s -O1 -s10+s -s20+s -s29+s -r1+s -a2 -As
        -f-2 -t 5 -d0+s -d1+s -s2+s -d3+s -s4+s -d5+s -d6+s -r1+s -S -Ku -a1 -At,r,s -O1 -d10+s -d20+s -d29+s -r1+s -a2 -As
        -f-3 -t 6 -o0+s -o1+s -s2+s -o3+s -s4+s -o5+s -o6+s -r1+s -S -Ku -a1 -At,r,s -O1 -o10+s -o20+s -o29+s -r1+s -a2 -As
        -s1 -d1 -r1+s -S -a1 -As -s1+s -d2+s -r1+s -S -a2 -Art -o1+s -s3+s -d5+s -r1+s -S -a3 -Asn -f-1 -t 4 -O1 -a1 -As
        -s1 -q1 -d1 -s2+s -d4+s -s6+s -d8+s -s10+s -s12+s -s14+s -s16+s -s18+s -s20+s -r1+s -S -a1 -As -s1+s -d3+s -s5+s -a1
        -s1 -q2 -d1 -s2+s -d4+s -s6+s -d8+s -s10+s -s12+s -s14+s -s16+s -s18+s -s20+s -r1+s -S -a1 -As -s1+s -d3+s -s5+s -a1
        -d1 -q1 -s1 -d2+s -s4+s -d6+s -s8+s -d10+s -s12+s -d14+s -s16+s -d18+s -s20+s -r1+s -S -a1 -As -d1+s -s3+s -d5+s -a1
        -o1 -q1 -s1 -o2+s -s4+s -o6+s -s8+s -o10+s -s12+s -o14+s -s16+s -o18+s -s20+s -r1+s -S -a1 -As -o1+s -s3+s -o5+s -a1
        -f-1 -t 3 -O1 -s1+s -d2+s -o3+s -s4+s -d5+s -o6+s -s7+s -d8+s -o9+s -r1+s -S -Ku -a1 -At,r,s -f-2 -t 5 -s10+s -a2 -As
        -f-1 -t 4 -O2 -s1+s -d2+s -o3+s -s4+s -d5+s -o6+s -s7+s -d8+s -o9+s -r1+s -S -Ku -a1 -At,r,s -f-2 -t 6 -s10+s -a2 -Art
        -f-1 -t 5 -O1 -s1+s -d2+s -o3+s -s4+s -d5+s -o6+s -s7+s -d8+s -o9+s -r1+s -S -Ku -a1 -At,r,s -f-2 -t 7 -s10+s -a2 -Asn
        -s1 -d1 -s2 -d2 -s3 -d3 -s4 -d4 -s5 -d5 -r1+s -r2+s -r3+s -S -a1 -As -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -S -a1
        -o1 -d1 -o2 -d2 -o3 -d3 -o4 -d4 -o5 -d5 -r1+s -r2+s -r3+s -S -a1 -As -o1+s -d2+s -o3+s -d4+s -o5+s -d6+s -S -a1
        -s1+s -o1+s -s2+s -o2+s -s3+s -o3+s -s4+s -o4+s -s5+s -o5+s -r1+s -r2+s -r3+s -S -a1 -As -d1+s -s2+s -d3+s -s4+s -a1
        -f7 -O1 -s1+s -d2+s -s4+s -d6+s -s8+s -d10+s -s15+s -s20+s -s25+s -s29+s --md5sig -r1+s -S -Ku -a1 -At,r,s -s3+s -a1
        -f5 -O2 -s1+s -d2+s -s4+s -d6+s -s8+s -d10+s -s15+s -s20+s -s25+s -s29+s --md5sig -r1+s -S -Ku -a1 -At,r,s -s3+s -a1
        -s1 -d1 -a1 -At,r,s -s1+s -d3+s -s5+s -d7+s -s9+s -d11+s -s13+s -d15+s -s17+s -d19+s -r1+s -S -a2 -Art -f-1 -t 4 -a1
        -d1 -s1 -a1 -At,r,s -d1+s -s3+s -d5+s -s7+s -d9+s -d11+s -d13+s -d15+s -d17+s -d19+s -r1+s -S -a2 -Asn -f-1 -t 4 -a1
        -o1 -s1 -a1 -At,r,s -o1+s -s3+s -o5+s -o7+s -o9+s -o11+s -o13+s -o15+s -o17+s -o19+s -r1+s -S -a2 -Art -f-1 -t 4 -a1
        -s1 -d2 -s3 -d4 -s5 -d6 -f-1 -t 3 -O1 -Ku -r1+s -S -a1 -As -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -f-2 -t 5 -O1 -a2 -Art
        -s1 -d2 -s3 -d4 -s5 -d6 -f-1 -t 4 -O1 -Ku -r1+s -S -a1 -As -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -f-2 -t 6 -O1 -a2 -Asn
        -s1 -d2 -s3 -d4 -s5 -d6 -f-1 -t 5 -O1 -Ku -r1+s -S -a1 -As -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -f-2 -t 7 -O1 -a2 -Art
        -s1+s -d3+s -s6+s -d9+s -s12+s -d15+s -s18+s -d21+s -s24+s -d27+s -s30+s -d33+s -s36+s -r1+s -S -a1 -As -s2+s -d4+s -a1
        -d1+s -s3+s -d6+s -s9+s -d12+s -d15+s -d18+s -d21+s -d24+s -d27+s -d30+s -d33+s -d36+s -r1+s -S -a1 -As -d2+s -s4+s -a1
        -o1+s -s3+s -o6+s -s9+s -o12+s -s15+s -o18+s -o21+s -o24+s -o27+s -o30+s -o33+s -o36+s -r1+s -S -a1 -As -o2+s -s4+s -a1
        -s1 -q1 -Y -f-1 -t 4 -O1 -s2+s -d4+s -s6+s -d8+s -s10+s -d12+s -r1+s -S -Ku -a1 -At,r,s -s1+s -d3+s -s5+s -a2 -Art
        -d1 -q1 -Y -f-1 -t 5 -O1 -d2+s -s4+s -d6+s -s8+s -d10+s -d12+s -r1+s -S -Ku -a1 -At,r,s -d1+s -s3+s -d5+s -a2 -Asn
        -o1 -q1 -Y -f-1 -t 6 -O1 -o2+s -s4+s -o6+s -s8+s -o10+s -o12+s -r1+s -S -Ku -a1 -At,r,s -o1+s -s3+s -o5+s -a2 -Art
        -s0+s -d1+s -s2+s -d3+s -s4+s -d5+s -s6+s -d7+s -s8+s -s9+s -s10+s -r1+s -S -Ku -f-1 -t 4 -a1 -At,r,s -s1+s -d2+s -a2
        -d0+s -s1+s -d2+s -s3+s -d4+s -d5+s -d6+s -d7+s -d8+s -d9+s -d10+s -r1+s -S -Ku -f-1 -t 4 -a1 -At,r,s -d1+s -s2+s -a2
        -o0+s -s1+s -o2+s -s3+s -o4+s -s5+s -o6+s -s7+s -o8+s -o9+s -o10+s -r1+s -S -Ku -f-1 -t 4 -a1 -At,r,s -o1+s -s2+s -a2
        -s1 -d1 -o1 -s2 -d2 -o2 -s3 -d3 -o3 -r1+s -S -a1 -As -s1+s -d1+s -o1+s -s2+s -d2+s -o2+s -s3+s -d3+s -o3+s -S -a1
        -s1+s -d1+s -o1+s -s2+s -d2+s -o2+s -s3+s -d3+s -o3+s -r1+s -S -a1 -As -f-1 -t 4 -O1 -Ku -s4+s -d4+s -o4+s -S -a2 -Art
        -f-1 -t 3 -s1+s -d2+s -s4+s -d6+s -s8+s -d10+s -s12+s -s14+s -s16+s -s18+s -s20+s -r1+s -S -a1 -As -O1 -s29+s -a2 -Asn
        -f-1 -t 4 -s1+s -d2+s -s4+s -d6+s -s8+s -d10+s -s12+s -s14+s -s16+s -s18+s -s20+s -r1+s -S -a1 -As -O1 -s29+s -a2 -Art
        -f-1 -t 5 -s1+s -d2+s -s4+s -d6+s -s8+s -d10+s -s12+s -s14+s -s16+s -s18+s -s20+s -r1+s -S -a1 -As -O1 -s29+s -a2 -Asn
        -f-1 -t 6 -s1+s -d2+s -s4+s -d6+s -s8+s -d10+s -s12+s -s14+s -s16+s -s18+s -s20+s -r1+s -S -a1 -As -O1 -s29+s -a2 -Art
        -s1 -d1 -r1+s -r2+s -S -Ku -a1 -At,r,s -s2+s -d4+s -s6+s -d8+s -s10+s -d12+s -s14+s -s16+s -r1+s -S -a2 -As -s3+s -a1
        -d1 -s1 -r1+s -r2+s -S -Ku -a1 -At,r,s -d2+s -s4+s -d6+s -d8+s -d10+s -d12+s -d14+s -d16+s -r1+s -S -a2 -As -d3+s -a1
        -o1 -d1 -r1+s -r2+s -S -Ku -a1 -At,r,s -o2+s -d4+s -o6+s -d8+s -o10+s -d12+s -o14+s -o16+s -r1+s -S -a2 -As -o3+s -a1
        -s2 -d3+s -s5+s -d7+s -s9+s -d11+s -s13+s -d15+s -s17+s -d19+s -s21+s -d23+s -s25+s -r1+s -S -a1 -As -s1+s -d2+s -a1
        -d2 -s3+s -d5+s -s7+s -d9+s -d11+s -d13+s -d15+s -d17+s -d19+s -d21+s -d23+s -d25+s -r1+s -S -a1 -As -d1+s -s2+s -a1
        -o2 -s3+s -o5+s -s7+s -o9+s -o11+s -o13+s -o15+s -o17+s -o19+s -o21+s -o23+s -o25+s -r1+s -S -a1 -As -o1+s -s2+s -a1
        -f-2 -t 4 -O1 -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -s7+s -d8+s -s9+s -d10+s -r1+s -S -Ku -a1 -At,r,s -s15+s -s29+s -a2
        -f-3 -t 5 -O2 -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -s7+s -d8+s -s9+s -d10+s -r1+s -S -Ku -a1 -At,r,s -s15+s -s29+s -a2
        -s1 -d1 -s5+s -d10+s -s15+s -s20+s -s25+s -s30+s -s35+s -s40+s -s45+s -d50+s -r1+s -S -a1 -As -s1+s -d3+s -s6+s -a1
        -d1 -s1 -d5+s -s10+s -d15+s -s20+s -d25+s -s30+s -d35+s -s40+s -d45+s -s50+s -r1+s -S -a1 -As -d1+s -s3+s -d6+s -a1
        -o1 -d1 -o5+s -o10+s -o15+s -o20+s -o25+s -o30+s -o35+s -o40+s -o45+s -o50+s -r1+s -S -a1 -As -o1+s -d3+s -o6+s -a1
        -f7 -O1 -s2+s -d4+s -s8+s -d12+s -s16+s -d20+s -s24+s -s29+s --md5sig -r1+s -S -a1 -At,r,s -f-1 -t 4 -s1+s -d3+s -a2
        -s1 -q1 -f-1 -t 3 -O1 -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -r1+s -S -Ku -a1 -At,r,s -s2+s -s4+s -s6+s -d8+s -a2 -Art
        -s1 -q1 -f-1 -t 4 -O1 -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -r1+s -S -Ku -a1 -At,r,s -s2+s -d4+s -s6+s -d8+s -a2 -Asn
        -s1 -q1 -f-1 -t 5 -O1 -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -r1+s -S -Ku -a1 -At,r,s -s2+s -d4+s -s6+s -d8+s -a2 -Art
        -s1+s -d2+s -o3+s -s4+s -d5+s -o6+s -s7+s -d8+s -o9+s -s10+s -d11+s -o12+s -r1+s -r2+s -S -Ku -f-1 -t 4 -O1 -a1 -At,r,s
        -d1 -s1+s -o1+s -d2+s -s3+s -o4+s -d5+s -s6+s -o7+s -d8+s -s9+s -o10+s -r1+s -S -Ku -f-2 -t 5 -O1 -s29+s -a1 -At,r,s -a2
    """.trimIndent().lines().map { it.trim() }.filter { it.isNotEmpty() }

    /** Все расширенные наборы. Названия зависят от текущего языка, поэтому список собирается при обращении. */
    val all: List<BuiltinConfig> get() = ARGS.mapIndexed { index, args ->
        val number = index + 1
        BuiltinConfig(
            id = "x$number",
            name = trNow(titleOf(args, number, russian = true), titleOf(args, number, russian = false)),
            description = trNow(describe(args, number, russian = true), describe(args, number, russian = false)),
            args = args,
        )
    }

    /** Количество наборов — для прогресса и проверок. */
    val count: Int get() = ARGS.size

    /** Порядок приёмов в названии: сначала самые заметные. */
    private val TITLE_ORDER = listOf("split", "disorder", "oob", "fake", "ttl", "tlsrec", "md5sig", "auto", "fake-offset", "sack")

    /** Приёмы в строке, в устойчивом порядке. */
    private fun featuresOf(args: String): List<String> {
        val found = mutableSetOf<String>()
        for (t in args.split(Regex("\\s+"))) {
            when {
                t == "--split" || (t.startsWith("-s") && numericAt(t, 2)) -> found += "split"
                t == "--disorder" || t == "-d" || (t.startsWith("-d") && numericAt(t, 2)) -> found += "disorder"
                t == "--oob" || t == "--disoob" ||
                    (t.startsWith("-o") && numericAt(t, 2)) ||
                    (t.startsWith("-q") && numericAt(t, 2)) -> found += "oob"
                t == "--fake" || (t.startsWith("-f") && numericAt(t, 2)) -> found += "fake"
                t == "--ttl" || t == "-t" || (t.startsWith("-t") && numericAt(t, 2)) -> found += "ttl"
                t == "--tlsrec" || (t.startsWith("-r") && numericAt(t, 2)) -> found += "tlsrec"
                t == "-S" || t == "--md5sig" -> found += "md5sig"
                t == "--auto" || t.startsWith("-A") -> found += "auto"
                t == "--fake-offset" || (t.startsWith("-O") && t.length > 2) -> found += "fake-offset"
                t == "-Y" || t == "--drop-sack" -> found += "sack"
            }
        }
        return TITLE_ORDER.filter { it in found }
    }

    /** true, если в позиции [at] стоит цифра: -s1, -d3+s, -f-1. */
    private fun numericAt(token: String, at: Int): Boolean =
        token.length > at && (token[at].isDigit() || token[at] == '-')

    /** «Дробление, disorder и TLS-записи №12» / «Split, disorder and TLS records #12». */
    private fun titleOf(args: String, number: Int, russian: Boolean): String {
        val names = featuresOf(args).take(3).map { if (russian) ruName(it) else enName(it) }
        val base = when (names.size) {
            0 -> if (russian) "Набор ByeDPI" else "ByeDPI set"
            1 -> names[0]
            2 -> names[0] + (if (russian) " и " else " and ") + names[1]
            else -> names.dropLast(1).joinToString(", ") + (if (russian) " и " else " and ") + names.last()
        }
        val title = base.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        return title + (if (russian) " №$number" else " #$number")
    }

    /** Подробное описание набора: позиции дробления, disorder, fake, TTL и остальные приёмы. */
    private fun describe(args: String, number: Int, russian: Boolean): String {
        val details = parseDetails(args)
        val body = if (details.isEmpty()) {
            if (russian) "готовый набор аргументов ByeDPI" else "a ready-to-use ByeDPI argument set"
        } else {
            details.joinToString("; ") { if (russian) it.ru else it.en }
        }
        return if (russian) "Набор №$number: $body." else "Set #$number: $body."
    }

    private data class Detail(val ru: String, val en: String)

    private fun parseDetails(args: String): List<Detail> {
        val tokens = args.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val out = mutableListOf<Detail>()
        var i = 0
        while (i < tokens.size) {
            val t = tokens[i]
            fun value(): String = tokens.getOrNull(i + 1).orEmpty()
            when {
                t == "--split" -> { out += Detail("дробление ${value()}", "split ${value()}"); i++ }
                short(t, 's') -> out += Detail("дробление ${t.substring(2)}", "split ${t.substring(2)}")
                t == "--disorder" -> { out += Detail("disorder ${value()}", "disorder ${value()}"); i++ }
                short(t, 'd') -> out += Detail("disorder ${t.substring(2)}", "disorder ${t.substring(2)}")
                t == "--oob" -> { out += Detail("OOB ${value()}", "OOB ${value()}"); i++ }
                short(t, 'o') -> out += Detail("OOB ${t.substring(2)}", "OOB ${t.substring(2)}")
                t == "--disoob" -> { out += Detail("disorder + OOB ${value()}", "disorder + OOB ${value()}"); i++ }
                short(t, 'q') -> out += Detail("disorder + OOB ${t.substring(2)}", "disorder + OOB ${t.substring(2)}")
                t == "--fake" -> { out += Detail("fake ${value()}", "fake ${value()}"); i++ }
                short(t, 'f') -> out += Detail("fake ${t.substring(2)}", "fake ${t.substring(2)}")
                t == "--ttl" -> { out += Detail("TTL fake ${value()}", "fake TTL ${value()}"); i++ }
                t == "-t" -> { out += Detail("TTL fake ${value()}", "fake TTL ${value()}"); i++ }
                t == "--tlsrec" -> { out += Detail("TLS-запись ${value()}", "TLS record ${value()}"); i++ }
                short(t, 'r') -> out += Detail("TLS-запись ${t.substring(2)}", "TLS record ${t.substring(2)}")
                t == "--fake-offset" -> { out += Detail("смещение fake ${value()}", "fake offset ${value()}"); i++ }
                short(t, 'O') -> out += Detail("смещение fake ${t.substring(2)}", "fake offset ${t.substring(2)}")
                short(t, 'a') -> out += Detail("UDP-fake ×${t.substring(2)}", "UDP fake ×${t.substring(2)}")
                t == "-S" || t == "--md5sig" -> out += Detail("MD5-подпись для fake", "MD5 signature for fake")
                t == "-Y" || t == "--drop-sack" -> out += Detail("отбрасывать SACK", "drop SACK packets")
                t == "--auto" -> { out += autoDetail(value()); i++ }
                short(t, 'A') -> out += autoDetail(t.substring(2))
                t == "--proto" -> { out += protoDetail(value()); i++ }
                short(t, 'K') -> out += protoDetail(t.substring(2))
                else -> {
                    // Неизвестный или служебный флаг не описываем.
                }
            }
            i++
        }
        return out
    }

    /** Короткий флаг вида -s1, -s1+s, -f-1 (но не --split). */
    private fun short(token: String, letter: Char): Boolean =
        token.length > 1 && token[0] == '-' && token[1] == letter

    private fun autoDetail(arg: String): Detail {
        if (arg.isBlank()) return Detail("авто-режим", "auto mode")
        val ru = arg.split(',').mapNotNull {
            when (it) {
                "t" -> "torst"
                "r" -> "редирект"
                "s" -> "SSL-ошибка"
                "c" -> "connect"
                "n" -> "без переподключения"
                else -> null
            }
        }.joinToString(", ").ifEmpty { arg }
        val en = arg.split(',').mapNotNull {
            when (it) {
                "t" -> "torst"
                "r" -> "redirect"
                "s" -> "SSL error"
                "c" -> "connect"
                "n" -> "no reconnect"
                else -> null
            }
        }.joinToString(", ").ifEmpty { arg }
        return Detail("авто-режим ($ru)", "auto mode ($en)")
    }

    private fun protoDetail(arg: String): Detail {
        if (arg.isEmpty()) return Detail("протоколы: любые", "protocols: any")
        val names = arg.mapNotNull {
            when (it) {
                't' -> "TLS"
                'h' -> "HTTP"
                'u' -> "UDP"
                'i' -> "IPv4"
                else -> null
            }
        }
        return when {
            names == listOf("UDP") -> Detail("только UDP", "UDP only")
            names == listOf("TLS") -> Detail("только TLS", "TLS only")
            names.isEmpty() -> Detail("протоколы: $arg", "protocols: $arg")
            else -> Detail("протоколы: ${names.joinToString(", ")}", "protocols: ${names.joinToString(", ")}")
        }
    }

    private fun ruName(tag: String): String = when (tag) {
        "split" -> "дробление"
        "disorder" -> "disorder"
        "oob" -> "OOB"
        "fake" -> "fake"
        "ttl" -> "TTL"
        "tlsrec" -> "TLS-записи"
        "md5sig" -> "MD5-подпись"
        "auto" -> "авто-режим"
        "fake-offset" -> "смещение fake"
        "sack" -> "SACK"
        else -> tag
    }

    private fun enName(tag: String): String = when (tag) {
        "oob" -> "OOB"
        "ttl" -> "TTL"
        "tlsrec" -> "TLS records"
        "md5sig" -> "MD5 signature"
        "auto" -> "auto mode"
        "fake-offset" -> "fake offset"
        "sack" -> "SACK"
        else -> tag
    }
}
