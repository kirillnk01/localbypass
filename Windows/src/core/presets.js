'use strict';
// Конфигурации ByeDPI для ПК. 
// Содержит 14 базовых рекомендаций из README и твои 200 стратегий (1-200).

// 1. Базовые рекомендации из README ByeDPI (14 шт.)
const BASE_BUILTIN = [
  { id: 'w1', platforms: ['win32'], name: 'Windows: split и disorder', args: '--split 1+s --disorder 3+s' },
  { id: 'w2', platforms: ['win32'], name: 'Windows: disorder и fake 7', args: '--disorder 1 --fake 7' },
  { id: 'w3', platforms: ['win32'], name: 'Windows: disorder и fake -1', args: '--disorder 1 --fake -1' },
  { id: 'l1', platforms: ['linux'], name: 'Linux: disorder', args: '--disorder 1' },
  { id: 'l2', platforms: ['linux'], name: 'Linux: fake и md5sig', args: '--fake -1 --md5sig' },
  { id: 'a1', platforms: ['win32', 'linux'], name: 'Авто: disorder при блокировке', args: '--disorder 1 --auto=torst --tlsrec 1+s' },
  { id: 'a2', platforms: ['win32', 'linux'], name: 'Авто: fake с TTL 8', args: '--fake -1 --ttl 8' },
  { id: 'c1', platforms: ['win32', 'linux'], name: 'OOB и disorder', args: '--disoob 3 --disorder 7' },
  { id: 'c2', platforms: ['win32', 'linux'], name: 'Разбиение в позициях 7 и 23', args: '--split 7 --disorder 23' },
  { id: 'c3', platforms: ['win32', 'linux'], name: 'Fake на 7 байте', args: '--fake 7' },
  { id: 'c4', platforms: ['win32', 'linux'], name: 'TLS-записи с авто-режимом', args: '--tlsrec 3+s --auto=torst --timeout 3' },
  { id: 'c5', platforms: ['win32', 'linux'], name: 'Fake с TTL 10, авто по SSL', args: '--fake -1 --ttl 10 --auto=ssl_err' },
  { id: 'c6', platforms: ['win32', 'linux'], name: 'OOB в SNI', args: '--oob 3+s' },
  { id: 'c7', platforms: ['win32', 'linux'], name: 'Disorder для HTTP и TLS', args: '--proto=http,tls --disorder 3 --auto=none' },
];

// 2. Твои 200 стратегий (Сырой текст, от 1 до 200)
const RAW_STRATEGIES = `
1. -s1 -d1 -r1+s -S -a1 -As
2. -s1+s -d2+s -r1+s -S -a1 -As
3. -d1 -d3+s -s6+s -d9+s -s12+s -d15+s -s20+s -d25+s -s30+s -d35+s -r1+s -S -a1 -As
4. -s1 -q1 -Y -a2 -Art -f-1 -r1+s -a3 -Asn
5. -d1+s -O1 -s29+s -t 5 -An -Ku -a5 -s443+s -d80+s -d443+s
6. -o1 -d1 -a1 -At,r,s -s1 -d1 -s5+s -s10+s -s15+s -s20+s -r1+s -S -a1
7. -f7 -O1 -s29+s --md5sig
8. -s0+s -d1+s -s2+s -d3+s -r1+s -S -a1 -Asn
9. -o1 -s2+s -d4+s -f-1 -t 4 -a1 -As
10. -d1 -s3+s -d5+s -s7+s -r1+s -Ku -a2
11. -s1 -d2 -o1 -r1+s -f-2 -a3 -At
12. -o1+s -s3+s -d5+s -f-1 -a2 -Art
13. -d1+s -s2+s -d4+s -s6+s -r1+s -a1 -Asn
14. -s29+s -O1 -t 3 -a1 -As
15. -f-1 -r1+s -s1+s -d3+s -S -a2
16. -o2+s -d1+s -s4+s -r1+s -Ku -a1
17. -s1+s -f-1 -t 5 -r1+s -a3 -At
18. -d3+s -s6+s -d9+s -r1+s -S -a1
19. -s0+s -o1+s -r1+s -f-1 -a1 -As
20. -s1 -d1 -s5+s -s10+s -s15+s -s20+s -r1+s -S -a1 -As -s1 -d1 -s5+s -s10+s -s15+s -s20+s -S -a1
21. -o1 -d1 -a1 -At,r,s -d1+s -s3+s -d5+s -r1+s -a2 -Asn
22. -s1 -q1 -a1 -As -d1 -s2+s -d4+s -r1+s -a2 -Art
23. -f-1 -s1+s -d2+s -o1 -r1+s -S -a1 -At,r,s
24. -d1 -s1+s -o1+s -r1+s -t 4 -f-1 -a2 -As
25. -s2 -d2 -o2 -r1+s -S -a1 -As
26. -s3 -d3 -o3 -r1+s -S -a2 -Art
27. -s1+s -o1+s -d1+s -r1+s -a1 -Asn
28. -s2+s -o2+s -d2+s -r1+s -a2 -As
29. -d1 -s2 -d3 -s4 -r1+s -S -a1 -As
30. -d2 -s4 -d6 -s8 -r1+s -S -a1 -As
31. -s1 -s3+s -s5+s -s7+s -s9+s -r1+s -a1 -As
32. -d1 -d3+s -d5+s -d7+s -d9+s -r1+s -a1 -As
33. -o1 -o3+s -o5+s -o7+s -o9+s -r1+s -a1 -As
34. -f-1 -t 3 -s1+s -d2+s -r1+s -a1 -As
35. -f-1 -t 4 -s1+s -d2+s -r1+s -a1 -As
36. -f-1 -t 5 -s1+s -d2+s -r1+s -a1 -As
37. -f-1 -t 6 -s1+s -d2+s -r1+s -a1 -As
38. -f-1 -t 7 -s1+s -d2+s -r1+s -a1 -As
39. -f-2 -t 4 -s2+s -d4+s -r1+s -a2 -Art
40. -f-3 -t 5 -s3+s -d6+s -r1+s -a2 -Asn
41. -f-1 -O1 -s1+s -d2+s -r1+s -a1 -As
42. -f-1 -O2 -s1+s -d2+s -r1+s -a1 -As
43. -f-2 -O1 -s2+s -d3+s -r1+s -a2 -Art
44. -s1 -d1 -f-1 -t 4 -O1 -r1+s -S -a1 -As
45. -s1+s -d1+s -f-1 -t 5 -O1 -r1+s -S -a1 -As
46. -s0+s -f-1 -t 4 -r1+s -a1 -As
47. -d0+s -f-1 -t 4 -r1+s -a1 -As
48. -o0+s -f-1 -t 4 -r1+s -a1 -As
49. -s1 -q1 -d1 -r1+s -S -a1 -As
50. -s2 -q1 -d2 -r1+s -S -a1 -As
51. -s1+s -q1 -d1+s -r1+s -S -a1 -As
52. -s1 -q2 -d2 -r1+s -S -a2 -Art
53. -s1 -Y -d1 -r1+s -S -a1 -As
54. -s1+s -Y -d2+s -r1+s -S -a1 -As
55. -d1 -Y -f-1 -t 4 -r1+s -a2 -Asn
56. -o1 -Y -s2+s -d4+s -r1+s -a1 -As
57. -s1 -d1 -r1+s -Ku -a1 -As
58. -s1+s -d2+s -r1+s -Ku -a2 -Art
59. -d1 -s3+s -d5+s -r1+s -Ku -a1 -Asn
60. -o1 -s2+s -d3+s -r1+s -Ku -a3 -At
61. -s1 -d1 -r1+s -S -Ku -f-1 -t 4 -a1 -As
62. -s29+s -O1 -r1+s -S -a1 -As
63. -s29+s -O2 -r1+s -S -a1 -As
64. -d29+s -O1 -r1+s -S -a1 -As
65. -o29+s -O1 -r1+s -S -a1 -As
66. -s15+s -s29+s -O1 -t 4 -r1+s -a1 -As
67. -d10+s -d29+s -O1 -t 5 -r1+s -a1 -As
68. -f7 -O1 -s15+s -s29+s --md5sig -a1 -As
69. -f5 -O1 -s20+s --md5sig -r1+s -a1 -As
70. -f3 -O2 -s25+s --md5sig -r1+s -a2 -Art
71. -s1+s -d2+s --md5sig -r1+s -S -a1 -As
72. -o1+s -s3+s --md5sig -f-1 -t 4 -a1 -As
73. -s1 -d1 -a1 -At,r,s -s2+s -d4+s -r1+s -a1 -As
74. -o1 -s1 -a1 -At,r,s -d1+s -s3+s -r1+s -a2 -Art
75. -d1 -o1 -a1 -At,r,s -f-1 -t 4 -s2+s -r1+s -a1 -Asn
76. -s1 -d2 -o3 -a1 -At,r,s -s4+s -d5+s -r1+s -S -a1 -As
77. -s1+s -d1+s -o1+s -a1 -At,r,s -f-1 -t 5 -r1+s -a2 -As
78. -s1 -d1 -s2 -d2 -s3 -d3 -r1+s -S -a1 -As
79. -s1+s -d1+s -s2+s -d2+s -s3+s -d3+s -r1+s -S -a1 -As
80. -o1 -s2 -o3 -s4 -o5 -s6 -r1+s -S -a1 -As
81. -o1+s -s2+s -o3+s -s4+s -o5+s -s6+s -r1+s -S -a1 -As
82. -d1 -s5+s -d10+s -s15+s -d20+s -s25+s -r1+s -S -a1 -As
83. -s1 -d5+s -s10+s -d15+s -s20+s -d25+s -r1+s -S -a1 -As
84. -s2 -d4+s -s6+s -d8+s -s10+s -d12+s -r1+s -S -a1 -As
85. -d2 -s4+s -d6+s -s8+s -d10+s -s12+s -r1+s -S -a1 -As
86. -s1 -d1 -r1+s -r2+s -r3+s -S -a1 -As
87. -s1+s -d2+s -r1+s -r2+s -S -a1 -As
88. -o1 -d1 -r1+s -r2+s -f-1 -t 4 -a1 -As
89. -s1 -d1 -f-1 -t 3 -r1+s -S -Ku -a1 -As -s2+s -d4+s -a1
90. -o1+s -d2+s -f-1 -t 4 -O1 -r1+s -S -a2 -Art -s3+s -a1
91. -s0+s -s1+s -s2+s -d3+s -r1+s -S -a1 -Asn
92. -d0+s -d1+s -d2+s -s3+s -r1+s -S -a1 -As
93. -o0+s -o1+s -o2+s -d3+s -r1+s -S -a1 -As
94. -s1 -q1 -f-1 -t 4 -O1 -s2+s -d4+s -r1+s -a1 -As
95. -s1 -Y -q1 -f-1 -t 5 -s1+s -d3+s -r1+s -a2 -Art
96. -d1 -s2+s -o3+s -f-2 -t 4 -Ku -r1+s -a1 -Asn
97. -s4+s -d8+s -o12+s -r1+s -S -a1 -As
98. -d4+s -s8+s -o12+s -r1+s -S -a1 -As
99. -s1 -d1 -o1 -f-1 -t 3 -O1 -Ku -Y -r1+s -S -a1 -At,r,s
100. -s1+s -d2+s -o3+s -f-1 -t 5 -O1 -s29+s -r1+s -S -a1 -At,r,s
101. -s1 -d2 -s4+s -d6+s -s8+s -d10+s -s12+s -d14+s -s16+s -d18+s -s20+s -r1+s -S -a1 -As -s1+s -d3+s -s5+s -d7+s -S -a1
102. -o1 -d1 -s2+s -o3+s -d4+s -s5+s -o6+s -d7+s -s8+s -o9+s -d10+s -r1+s -S -a1 -At,r,s -f-1 -t 4 -s1+s -d2+s -a2 -Asn
103. -f-1 -t 3 -O1 -s1+s -d2+s -s4+s -d6+s -s8+s -d10+s -s15+s -s20+s -s25+s -s29+s -r1+s -S -Ku -a1 -As -d1 -s3+s -a1
104. -s0+s -d1+s -o2+s -s3+s -d4+s -o5+s -s6+s -d7+s -o8+s -s9+s -d10+s -r1+s -r2+s -S -a1 -At,r,s -f-2 -t 5 -a2 -Art
105. -d1 -d3+s -s5+s -d7+s -s9+s -d11+s -s13+s -d15+s -s17+s -d19+s -s21+s -d23+s -s25+s -d27+s -s29+s -r1+s -S -a1 -As
106. -s1 -q1 -f-1 -t 4 -O1 -s2+s -d4+s -s6+s -d8+s -s10+s -d12+s -s14+s -d16+s -r1+s -S -Ku -a1 -At,r,s -s1+s -d2+s -a2
107. -o1+s -d2+s -s3+s -o4+s -d5+s -s6+s -o7+s -d8+s -s9+s -o10+s -r1+s -S -a1 -As -f-1 -t 3 -O2 -s15+s -s29+s -a1 -Asn
108. -f7 -O1 -s1+s -d3+s -s6+s -d9+s -s12+s -d15+s -s18+s -d21+s -s24+s -s29+s --md5sig -r1+s -S -a1 -As -s2+s -d4+s -a1
109. -s1 -d1 -o1 -a1 -At,r,s -f-1 -t 4 -s1+s -d2+s -s4+s -d6+s -s8+s -d10+s -r1+s -S -Ku -a2 -Art -o2+s -s3+s -d5+s -a1
110. -d1+s -O1 -s5+s -d10+s -s15+s -d20+s -s25+s -s29+s -t 5 -An -Ku -a5 -s443+s -d80+s -d443+s -s80+s -s443+s -d53+s -An
111. -s1 -d2 -s3 -d4 -s5 -d6 -s7 -d8 -s9 -d10 -s11 -d12 -s13 -d14 -s15 -r1+s -S -a1 -As -s1+s -d2+s -s3+s -d4+s -S -a1
112. -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -s7+s -d8+s -s9+s -d10+s -s11+s -d12+s -s13+s -d14+s -s15+s -r1+s -S -a1 -As
113. -o1 -s2 -o3 -s4 -o5 -s6 -o7 -s8 -o9 -s10 -o11 -s12 -o13 -s14 -o15 -r1+s -S -a1 -At,r,s -f-1 -t 4 -s1+s -d2+s -a2 -As
114. -f-1 -t 3 -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -s7+s -d8+s -r1+s -S -a1 -As -f-2 -t 5 -O1 -s2+s -d4+s -s6+s -a2 -Art
115. -f-1 -t 4 -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -s7+s -d8+s -r1+s -S -a1 -As -f-2 -t 6 -O1 -s2+s -d4+s -s6+s -a2 -Asn
116. -f-1 -t 5 -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -s7+s -d8+s -r1+s -S -a1 -As -f-2 -t 7 -O1 -s2+s -d4+s -s6+s -a2 -Art
117. -s1 -q1 -d1 -s3+s -d5+s -s7+s -d9+s -s11+s -d13+s -s15+s -d17+s -s19+s -r1+s -S -Ku -a1 -As -s2+s -d4+s -s6+s -a1
118. -s1+s -q1 -d1+s -s3+s -d5+s -s7+s -d9+s -s11+s -d13+s -s15+s -d17+s -s19+s -r1+s -S -Ku -a1 -As -s2+s -d4+s -s6+s -a1
119. -d1 -o1 -s1 -a1 -At,r,s -s1+s -d2+s -o3+s -s4+s -d5+s -o6+s -s7+s -d8+s -o9+s -r1+s -S -a2 -Asn -f-1 -t 4 -a1 -As
120. -s0+s -s1+s -s2+s -s3+s -s4+s -s5+s -s6+s -s7+s -s8+s -s9+s -s10+s -r1+s -r2+s -S -a1 -As -d1+s -d3+s -d5+s -S -a1
121. -d0+s -d1+s -d2+s -d3+s -d4+s -d5+s -d6+s -d7+s -d8+s -d9+s -d10+s -r1+s -r2+s -S -a1 -As -s1+s -s3+s -s5+s -S -a1
122. -o0+s -o1+s -o2+s -o3+s -o4+s -o5+s -o6+s -o7+s -o8+s -o9+s -o10+s -r1+s -r2+s -S -a1 -As -d1+s -d3+s -d5+s -S -a1
123. -f-1 -t 4 -O1 -s29+s -r1+s -S -a1 -As -f-1 -t 5 -O1 -s15+s -s29+s -r1+s -S -a2 -Art -s1+s -d2+s -s4+s -d6+s -S -a1
124. -f-2 -t 4 -O2 -s29+s -r1+s -S -a1 -As -f-2 -t 6 -O2 -s15+s -s29+s -r1+s -S -a2 -Asn -s1+s -d2+s -s4+s -d6+s -S -a1
125. -s1 -d1 -r1+s -S -Ku -f-1 -t 3 -O1 -a1 -At,r,s -s2+s -d4+s -s6+s -d8+s -s10+s -r1+s -S -Ku -a2 -Art -s3+s -d6+s -a1
126. -s1+s -d1+s -r1+s -S -Ku -f-1 -t 4 -O1 -a1 -At,r,s -s2+s -d4+s -s6+s -d8+s -s10+s -r1+s -S -Ku -a2 -Asn -s3+s -d6+s -a1
127. -d2 -s4+s -d6+s -s8+s -d10+s -s12+s -d14+s -s16+s -d18+s -s20+s -d22+s -s24+s -r1+s -S -a1 -As -o1+s -s3+s -d5+s -a1
128. -s2 -d4+s -s6+s -d8+s -s10+s -d12+s -s14+s -d16+s -d18+s -s20+s -d22+s -s24+s -r1+s -S -a1 -As -o1+s -s3+s -d5+s -a1
129. -f5 -O1 -s5+s -s10+s -s15+s -s20+s -s25+s -s29+s --md5sig -r1+s -S -a1 -As -d1+s -d3+s -d5+s -d7+s -S -a2 -Art
130. -f3 -O2 -s4+s -s8+s -s12+s -s16+s -s20+s -s24+s -s29+s --md5sig -r1+s -S -a1 -As -d2+s -d4+s -d6+s -d8+s -S -a2 -Asn
131. -s1 -d1 -s5+s -s10+s -s15+s -s20+s -s25+s -s30+s -s35+s -s40+s -r1+s -S -a1 -As -s1 -d1 -s5+s -s10+s -s15+s -s20+s -S -a1
132. -d1 -s1 -d5+s -d10+s -d15+s -d20+s -d25+s -d30+s -d35+s -d40+s -r1+s -S -a1 -As -d1 -s1 -d5+s -d10+s -d15+s -d20+s -S -a1
133. -o1 -d1 -o5+s -o10+s -o15+s -o20+s -o25+s -o30+s -o35+s -o40+s -r1+s -S -a1 -As -o1 -d1 -o5+s -o10+s -o15+s -o20+s -S -a1
134. -s1 -q1 -Y -a1 -At,r,s -f-1 -t 4 -s1+s -d2+s -s4+s -d6+s -s8+s -d10+s -r1+s -S -a2 -Art -s2+s -d3+s -s5+s -a3 -Asn
135. -s1+s -q1 -Y -a1 -At,r,s -f-1 -t 5 -s1+s -d2+s -s4+s -d6+s -s8+s -d10+s -r1+s -S -a2 -Asn -s2+s -d3+s -s5+s -a3 -Art
136. -d1 -Y -f-1 -t 4 -O1 -s2+s -d4+s -s6+s -d8+s -s10+s -d12+s -r1+s -S -Ku -a1 -As -o1+s -s3+s -d5+s -s7+s -a2 -Art
137. -o1 -Y -f-2 -t 5 -O1 -s2+s -d4+s -s6+s -d8+s -s10+s -d12+s -r1+s -S -Ku -a1 -As -d1+s -s3+s -d5+s -s7+s -a2 -Asn
138. -s1 -d2 -o3 -f-1 -t 3 -O1 -Ku -r1+s -S -a1 -At,r,s -s1+s -d2+s -o3+s -s4+s -d5+s -o6+s -r1+s -S -a2 -Art -s2+s -a1
139. -s1 -d2 -o3 -f-1 -t 4 -O1 -Ku -r1+s -S -a1 -At,r,s -s1+s -d2+s -o3+s -s4+s -d5+s -o6+s -r1+s -S -a2 -Asn -s2+s -a1
140. -s1 -d2 -o3 -f-1 -t 5 -O1 -Ku -r1+s -S -a1 -At,r,s -s1+s -d2+s -o3+s -s4+s -d5+s -o6+s -r1+s -S -a2 -Art -s2+s -a1
141. -s1+s -d1+s -s2+s -d2+s -s3+s -d3+s -s4+s -d4+s -s5+s -d5+s -s6+s -d6+s -r1+s -r2+s -S -a1 -As -f-1 -t 4 -O1 -a1
142. -d1+s -s1+s -d2+s -s2+s -d3+s -s3+s -d4+s -s4+s -d5+s -s5+s -d6+s -s6+s -r1+s -r2+s -S -a1 -As -f-1 -t 4 -O1 -a1
143. -o1+s -d1+s -o2+s -d2+s -o3+s -d3+s -o4+s -d4+s -o5+s -d5+s -o6+s -d6+s -r1+s -r2+s -S -a1 -As -f-1 -t 4 -O1 -a1
144. -s3 -d6+s -s9+s -d12+s -s15+s -d18+s -s21+s -d24+s -s27+s -d30+s -r1+s -S -a1 -As -s1+s -d2+s -s3+s -d4+s -S -a1
145. -d3 -s6+s -d9+s -s12+s -d15+s -s18+s -d21+s -s24+s -d27+s -s30+s -r1+s -S -a1 -As -d1+s -s2+s -d3+s -s4+s -S -a1
146. -o3 -s6+s -o9+s -s12+s -o15+s -s18+s -o21+s -s24+s -o27+s -s30+s -r1+s -S -a1 -As -o1+s -s2+s -o3+s -s4+s -S -a1
147. -f-1 -t 4 -s0+s -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -r1+s -S -Ku -a1 -At,r,s -O1 -s10+s -s20+s -s29+s -r1+s -a2 -As
148. -f-2 -t 5 -d0+s -d1+s -s2+s -d3+s -s4+s -d5+s -d6+s -r1+s -S -Ku -a1 -At,r,s -O1 -d10+s -d20+s -d29+s -r1+s -a2 -As
149. -f-3 -t 6 -o0+s -o1+s -s2+s -o3+s -s4+s -o5+s -s6+s -r1+s -S -Ku -a1 -At,r,s -O1 -o10+s -o20+s -o29+s -r1+s -a2 -As
150. -s1 -d1 -r1+s -S -a1 -As -s1+s -d2+s -r1+s -S -a2 -Art -o1+s -s3+s -d5+s -r1+s -S -a3 -Asn -f-1 -t 4 -O1 -a1 -As
151. -s1 -q1 -d1 -s2+s -d4+s -s6+s -d8+s -s10+s -d12+s -s14+s -d16+s -s18+s -s20+s -r1+s -S -a1 -As -s1+s -d3+s -s5+s -a1
152. -s1 -q2 -d1 -s2+s -d4+s -s6+s -d8+s -s10+s -d12+s -s14+s -d16+s -s18+s -s20+s -r1+s -S -a1 -As -s1+s -d3+s -s5+s -a1
153. -d1 -q1 -s1 -d2+s -s4+s -d6+s -s8+s -d10+s -s12+s -d14+s -s16+s -d18+s -s20+s -r1+s -S -a1 -As -d1+s -s3+s -d5+s -a1
154. -o1 -q1 -s1 -o2+s -s4+s -o6+s -s8+s -o10+s -s12+s -o14+s -s16+s -o18+s -s20+s -r1+s -S -a1 -As -o1+s -s3+s -o5+s -a1
155. -f-1 -t 3 -O1 -s1+s -d2+s -o3+s -s4+s -d5+s -o6+s -s7+s -d8+s -o9+s -r1+s -S -Ku -a1 -At,r,s -f-2 -t 5 -s10+s -a2 -As
156. -f-1 -t 4 -O2 -s1+s -d2+s -o3+s -s4+s -d5+s -o6+s -s7+s -d8+s -o9+s -r1+s -S -Ku -a1 -At,r,s -f-2 -t 6 -s10+s -a2 -Art
157. -f-1 -t 5 -O1 -s1+s -d2+s -o3+s -s4+s -d5+s -o6+s -s7+s -d8+s -o9+s -r1+s -S -Ku -a1 -At,r,s -f-2 -t 7 -s10+s -a2 -Asn
158. -s1 -d1 -s2 -d2 -s3 -d3 -s4 -d4 -s5 -d5 -r1+s -r2+s -r3+s -S -a1 -As -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -S -a1
159. -o1 -d1 -o2 -d2 -o3 -d3 -o4 -d4 -o5 -d5 -r1+s -r2+s -r3+s -S -a1 -As -o1+s -d2+s -o3+s -d4+s -o5+s -d6+s -S -a1
160. -s1+s -o1+s -s2+s -o2+s -s3+s -o3+s -s4+s -o4+s -s5+s -o5+s -r1+s -r2+s -r3+s -S -a1 -As -d1+s -s2+s -d3+s -s4+s -a1
161. -f7 -O1 -s1+s -d2+s -s4+s -d6+s -s8+s -d10+s -s15+s -s20+s -s25+s -s29+s --md5sig -r1+s -S -Ku -a1 -At,r,s -s3+s -a1
162. -f5 -O2 -s1+s -d2+s -s4+s -d6+s -s8+s -d10+s -s15+s -s20+s -s25+s -s29+s --md5sig -r1+s -S -Ku -a1 -At,r,s -s3+s -a1
163. -s1 -d1 -a1 -At,r,s -s1+s -d3+s -s5+s -d7+s -s9+s -d11+s -s13+s -d15+s -s17+s -d19+s -r1+s -S -a2 -Art -f-1 -t 4 -a1
164. -d1 -s1 -a1 -At,r,s -d1+s -s3+s -d5+s -s7+s -d9+s -d11+s -d13+s -d15+s -d17+s -d19+s -r1+s -S -a2 -Asn -f-1 -t 4 -a1
165. -o1 -s1 -a1 -At,r,s -o1+s -s3+s -o5+s -s7+s -o9+s -o11+s -o13+s -o15+s -o17+s -o19+s -r1+s -S -a2 -Art -f-1 -t 4 -a1
166. -s1 -d2 -s3 -d4 -s5 -d6 -f-1 -t 3 -O1 -Ku -r1+s -S -a1 -As -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -f-2 -t 5 -O1 -a2 -Art
167. -s1 -d2 -s3 -d4 -s5 -d6 -f-1 -t 4 -O1 -Ku -r1+s -S -a1 -As -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -f-2 -t 6 -O1 -a2 -Asn
168. -s1 -d2 -s3 -d4 -s5 -d6 -f-1 -t 5 -O1 -Ku -r1+s -S -a1 -As -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -f-2 -t 7 -O1 -a2 -Art
169. -s1+s -d3+s -s6+s -d9+s -s12+s -d15+s -s18+s -d21+s -s24+s -d27+s -s30+s -d33+s -s36+s -r1+s -S -a1 -As -s2+s -d4+s -a1
170. -d1+s -s3+s -d6+s -s9+s -d12+s -s15+s -d18+s -s21+s -d24+s -d27+s -d30+s -d33+s -d36+s -r1+s -S -a1 -As -d2+s -s4+s -a1
171. -o1+s -s3+s -o6+s -s9+s -o12+s -s15+s -o18+s -s21+s -o24+s -s27+s -o30+s -s33+s -o36+s -r1+s -S -a1 -As -o2+s -s4+s -a1
172. -s1 -q1 -Y -f-1 -t 4 -O1 -s2+s -d4+s -s6+s -d8+s -s10+s -d12+s -r1+s -S -Ku -a1 -At,r,s -s1+s -d3+s -s5+s -a2 -Art
173. -d1 -q1 -Y -f-1 -t 5 -O1 -d2+s -s4+s -d6+s -s8+s -d10+s -d12+s -r1+s -S -Ku -a1 -At,r,s -d1+s -s3+s -d5+s -a2 -Asn
174. -o1 -q1 -Y -f-1 -t 6 -O1 -o2+s -s4+s -o6+s -s8+s -o10+s -o12+s -r1+s -S -Ku -a1 -At,r,s -o1+s -s3+s -o5+s -a2 -Art
175. -s0+s -d1+s -s2+s -d3+s -s4+s -d5+s -s6+s -d7+s -s8+s -d9+s -s10+s -r1+s -S -Ku -f-1 -t 4 -a1 -At,r,s -s1+s -d2+s -a2
176. -d0+s -s1+s -d2+s -s3+s -d4+s -d5+s -d6+s -d7+s -d8+s -d9+s -d10+s -r1+s -S -Ku -f-1 -t 4 -a1 -At,r,s -d1+s -s2+s -a2
177. -o0+s -s1+s -o2+s -s3+s -o4+s -s5+s -o6+s -s7+s -o8+s -s9+s -o10+s -r1+s -S -Ku -f-1 -t 4 -a1 -At,r,s -o1+s -s2+s -a2
178. -s1 -d1 -o1 -s2 -d2 -o2 -s3 -d3 -o3 -r1+s -S -a1 -As -s1+s -d1+s -o1+s -s2+s -d2+s -o2+s -s3+s -d3+s -o3+s -S -a1
179. -s1+s -d1+s -o1+s -s2+s -d2+s -o2+s -s3+s -d3+s -o3+s -r1+s -S -a1 -As -f-1 -t 4 -O1 -Ku -s4+s -d4+s -o4+s -S -a2 -Art
180. -f-1 -t 3 -s1+s -d2+s -s4+s -d6+s -s8+s -d10+s -s12+s -d14+s -s16+s -d18+s -s20+s -r1+s -S -a1 -As -O1 -s29+s -a2 -Asn
181. -f-1 -t 4 -s1+s -d2+s -s4+s -d6+s -s8+s -d10+s -s12+s -d14+s -s16+s -d18+s -s20+s -r1+s -S -a1 -As -O1 -s29+s -a2 -Art
182. -f-1 -t 5 -s1+s -d2+s -s4+s -d6+s -s8+s -d10+s -s12+s -d14+s -s16+s -d18+s -s20+s -r1+s -S -a1 -As -O1 -s29+s -a2 -Asn
183. -f-1 -t 6 -s1+s -d2+s -s4+s -d6+s -s8+s -d10+s -s12+s -d14+s -s16+s -d18+s -s20+s -r1+s -S -a1 -As -O1 -s29+s -a2 -Art
184. -s1 -d1 -r1+s -r2+s -S -Ku -a1 -At,r,s -s2+s -d4+s -s6+s -d8+s -s10+s -d12+s -s14+s -d16+s -r1+s -S -a2 -As -s3+s -a1
185. -d1 -s1 -r1+s -r2+s -S -Ku -a1 -At,r,s -d2+s -s4+s -d6+s -s8+s -d10+s -d12+s -d14+s -d16+s -r1+s -S -a2 -As -d3+s -a1
186. -o1 -d1 -r1+s -r2+s -S -Ku -a1 -At,r,s -o2+s -d4+s -o6+s -d8+s -o10+s -d12+s -o14+s -d16+s -r1+s -S -a2 -As -o3+s -a1
187. -s2 -d3+s -s5+s -d7+s -s9+s -d11+s -s13+s -d15+s -s17+s -d19+s -s21+s -d23+s -s25+s -r1+s -S -a1 -As -s1+s -d2+s -a1
188. -d2 -s3+s -d5+s -s7+s -d9+s -d11+s -d13+s -d15+s -d17+s -d19+s -d21+s -d23+s -d25+s -r1+s -S -a1 -As -d1+s -s2+s -a1
189. -o2 -s3+s -o5+s -s7+s -o9+s -s11+s -o13+s -s15+s -o17+s -s19+s -o21+s -s23+s -o25+s -r1+s -S -a1 -As -o1+s -s2+s -a1
190. -f-2 -t 4 -O1 -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -s7+s -d8+s -s9+s -d10+s -r1+s -S -Ku -a1 -At,r,s -s15+s -s29+s -a2
191. -f-3 -t 5 -O2 -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -s7+s -d8+s -s9+s -d10+s -r1+s -S -Ku -a1 -At,r,s -s15+s -s29+s -a2
192. -s1 -d1 -s5+s -d10+s -s15+s -d20+s -s25+s -d30+s -s35+s -d40+s -s45+s -d50+s -r1+s -S -a1 -As -s1+s -d3+s -s6+s -a1
193. -d1 -s1 -d5+s -s10+s -d15+s -s20+s -d25+s -s30+s -d35+s -s40+s -d45+s -s50+s -r1+s -S -a1 -As -d1+s -s3+s -d6+s -a1
194. -o1 -d1 -o5+s -d10+s -o15+s -d20+s -o25+s -d30+s -o35+s -d40+s -o45+s -o50+s -r1+s -S -a1 -As -o1+s -d3+s -o6+s -a1
195. -f7 -O1 -s2+s -d4+s -s8+s -d12+s -s16+s -d20+s -s24+s -s29+s --md5sig -r1+s -S -a1 -At,r,s -f-1 -t 4 -s1+s -d3+s -a2
196. -s1 -q1 -f-1 -t 3 -O1 -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -r1+s -S -Ku -a1 -At,r,s -s2+s -d4+s -s6+s -d8+s -a2 -Art
197. -s1 -q1 -f-1 -t 4 -O1 -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -r1+s -S -Ku -a1 -At,r,s -s2+s -d4+s -s6+s -d8+s -a2 -Asn
198. -s1 -q1 -f-1 -t 5 -O1 -s1+s -d2+s -s3+s -d4+s -s5+s -d6+s -r1+s -S -Ku -a1 -At,r,s -s2+s -d4+s -s6+s -d8+s -a2 -Art
199. -s1+s -d2+s -o3+s -s4+s -d5+s -o6+s -s7+s -d8+s -o9+s -s10+s -d11+s -o12+s -r1+s -r2+s -S -Ku -f-1 -t 4 -O1 -a1 -At,r,s
200. -d1 -s1+s -o1+s -d2+s -s3+s -o4+s -d5+s -s6+s -o7+s -d8+s -s9+s -o10+s -r1+s -S -Ku -f-2 -t 5 -O1 -s29+s -a1 -At,r,s -a2
`;

// 3. Умный парсер для генерации названий (RU/EN)
const parseStrategy = (idStr, argsStr) => {
  const args = argsStr.trim();
  let featureRu = "Сплит";
  let featureEn = "Split";

  const hasS = args.includes('-s') || args.includes('--split');
  const hasD = args.includes('-d') || args.includes('--disorder');
  const hasO = args.includes('-o') || args.includes('--oob');
  const hasF = args.includes('-f') || args.includes('--fake');

  if (hasO && hasD && hasS) { featureRu = "OOB + Disorder + Split"; featureEn = "OOB + Disorder + Split"; }
  else if (hasF && hasO) { featureRu = "Fake + OOB"; featureEn = "Fake + OOB"; }
  else if (hasF && hasD) { featureRu = "Fake + Disorder"; featureEn = "Fake + Disorder"; }
  else if (hasF) { featureRu = "Fake + Split"; featureEn = "Fake + Split"; }
  else if (hasD) { featureRu = "Disorder + Split"; featureEn = "Disorder + Split"; }
  else if (hasO) { featureRu = "OOB + Split"; featureEn = "OOB + Split"; }

  return {
    id: `p${idStr}`,
    platforms: ['win32', 'linux'],
    name: `Стратегия ${idStr}: ${featureRu} / Strategy ${idStr}: ${featureEn}`,
    description: `Продвинутая конфигурация ByeDPI. / Advanced ByeDPI configuration.`,
    args: args
  };
};

// Очищаем текст от "1. ", "2. " и парсим
const PARSED_STRATEGIES = RAW_STRATEGIES.trim().split('\n').map(line => {
  // Ищем цифру(ы), точку, пробел, а затем все остальные аргументы
  const match = line.match(/^(\d+)\.\s+(.*)$/);
  if (match) {
    return parseStrategy(match[1], match[2]);
  }
  return null;
}).filter(Boolean);

// Собираем итоговый массив: 14 базовых + 200 твоих
const BUILTIN = [
  ...BASE_BUILTIN,
  ...PARSED_STRATEGIES
];

const CUSTOM_PREFIX = 'custom:';
const MAX_CUSTOM = 10;
const TAGS = ['split', 'disorder', 'oob', 'fake', 'ttl', 'tlsrec'];

function tagsOf(args) {
  const tags = new Set();
  for (const t of String(args).split(/\s+/)) {
    if (t === '--split' || t.startsWith('-s')) tags.add('split');
    else if (t === '--disorder' || t.startsWith('-d')) tags.add('disorder');
    else if (t.startsWith('-o')) tags.add('oob');
    else if (t === '--fake' || t.startsWith('-f')) tags.add('fake');
    else if (t === '--ttl' || t.startsWith('-t')) tags.add('ttl');
    else if (t.startsWith('-r')) tags.add('tlsrec');
  }
  return tags;
}

function listFor(platform = process.platform) {
  return BUILTIN.filter((b) => b.platforms.includes(platform));
}

function defaultIdFor(platform = process.platform) {
  return platform === 'win32' ? 'w1' : 'l1';
}

function resolve(id, customs = [], platform = process.platform) {
  if (String(id).startsWith(CUSTOM_PREFIX)) {
    const name = String(id).slice(CUSTOM_PREFIX.length);
    const found = customs.find((c) => c.name === name);
    if (found) return { id, title: found.name, args: found.args };
  }
  const list = listFor(platform);
  const b = list.find((x) => x.id === id) || list.find((x) => x.id === defaultIdFor(platform));
  return { id: b.id, title: b.name, args: b.args };
}

function nextBuiltinId(current, platform = process.platform) {
  const list = listFor(platform);
  const i = list.findIndex((x) => x.id === current);
  return list[(i + 1 + list.length) % list.length].id;
}

module.exports = { BUILTIN, CUSTOM_PREFIX, MAX_CUSTOM, TAGS, tagsOf, resolve, nextBuiltinId, listFor, defaultIdFor };