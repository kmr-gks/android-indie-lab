package jp.androidindielab.denken3calc.drill

internal val machines = listOf(
    template(
        "D3-M29", Subject.MACHINES, "直流機", "直流電動機の出力",
        "直流電動機の電機子回路を測定した。ブラシの電圧降下、鉄損、機械損は無視する。",
        given = """
        V|電機子端子電圧|V|100 110 120
        R_a|電機子抵抗|Ω|0.3 0.4 0.5
        I_a|電機子電流|A|24 30 36 40
        """,
        answer = "電動機の軸出力",
        steps = """
        E|V|V-R_a*I_a
        P|W|E*I_a
        """,
        errors = """
        V*I_a|電機子入力から銅損を差し引かなかった。
        (V+R_a*I_a)*I_a|発電機と同じ向きに抵抗降下を加えた。
        I_a^2*R_a|出力ではなく電機子銅損を求めた。
        V*I_a-2*I_a^2*R_a|電機子銅損を2回差し引いた。
        """,
        note = "電動機の逆起電力は端子電圧から電機子抵抗による降下を差し引いた値。",
        formula = "E = V − R_a × I_a\nP = E × I_a",
        substitution = "E = {V} − {R_a} × {I_a}\nP = E × {I_a}",
        extraSymbols = "E　逆起電力 [V]",
        reviewStatus = ReviewStatus.verified,
    ),
    template(
        "D3-M30-2", Subject.MACHINES, "直流機", "直流発電機の誘導起電力",
        "単重巻の直流発電機を一定速度で回す。磁束は1極当たりの値を用いる。",
        given = """
        p|極数|極|4 6 8
        Z|電機子の全導体数|本|360 480 600
        Phi|1極当たりの磁束|mWb|20 25 30
        n|回転速度|min⁻¹|600 750 900
        k|巻線||単重重ね巻 単重波巻
        """,
        answer = "電機子の誘導起電力",
        steps = """
        a||p+(2-p)*(k-1)
        E|V|p*Z*(Phi/1000)*n/(60*a)
        """,
        errors = """
        E*a|並列回路を1回路として扱った。
        E*a/(p+2-a)|重ね巻と波巻の並列回路数を取り違えた。
        E/p|磁束を全極分に換算せず、1極分のまま使った。
        E*a/2|巻線に関係なく並列回路数を2に固定した。
        """,
        conversion = "1 mWb = 10⁻³ Wb、1 min = 60 s。",
        note = "aは並列回路数。単重の重ね巻は極数、単重の波巻は2を使う。",
        formula = "E = pZΦn ÷ (60a)\na：重ね巻は極数、波巻は2",
        substitution = "E = {p} × {Z} × {Phi/1000} × {n} ÷ (60 × {p})|E = {p} × {Z} × {Phi/1000} × {n} ÷ (60 × 2)",
        extraSymbols = "a　電機子巻線の並列回路数 [回路]",
        reviewStatus = ReviewStatus.verified,
    ),
    template(
        "D3-M31-2", Subject.MACHINES, "誘導機", "誘導電動機の回転速度",
        "誘導電動機を一定の負荷で運転し、電源周波数とすべりを記録した。",
        given = """
        f|電源周波数|Hz|50 60
        p|極数|極|4 6 8
        s|すべり|%|3 4 5 6 8
        """,
        answer = "回転子の回転速度",
        steps = """
        N_s|min⁻¹|120*f/p
        N|min⁻¹|N_s*(1-s/100)
        """,
        errors = """
        N_s|同期速度をそのまま使った。
        N_s*(1+s/100)|すべりの分だけ加速すると考えた。
        N_s*(1-s/200)|すべりを半分にして使った。
        N_s*(1-2*s/100)|すべりを2倍の値で使った。
        N/2|極数を極対数に直さず、120の代わりに60を使った。
        """,
        conversion = "1% = 0.01。120は、極数を極対数に直す2と、秒を分に直す60の積。",
        note = "N_sは同期速度。電動機運転では回転速度が同期速度より低い。",
        formula = "N_s = 120f ÷ p\nN = N_s(1 − s)",
        substitution = "N_s = 120 × {f} ÷ {p}\nN = N_s × (1 − {s/100})",
        gap = 0.01,
        integer = true,
        extraSymbols = "N_s　同期速度 [min⁻¹]",
        reviewStatus = ReviewStatus.verified,
    ),
    template(
        "D3-M32", Subject.MACHINES, "誘導機", "誘導電動機の二次銅損",
        "誘導電動機の出力とすべりを測定した。機械損を無視して、軸出力を回転子の機械的出力とみなす。",
        given = """
        P_o|軸出力|kW|11 12 15 16 20 22 25
        s|すべり|%|6 7 8 9 10 11 12
        """,
        answer = "二次銅損",
        steps = """
        P_2|kW|P_o/(1-s/100)
        P_c|kW|P_2*s/100
        """,
        errors = """
        P_o*s/100|軸出力を二次入力として使った。
        P_2|二次入力をそのまま二次銅損とした。
        P_o*(s/100)/(1+s/100)|二次入力の計算で1にすべりを足した。
        P_c/(1-s/100)|軸出力を二次入力に戻す換算を、求めた二次銅損にも適用した。
        """,
        conversion = "1% = 0.01。電力をkWにそろえる。",
        note = "二次入力は二次銅損と機械的出力に分かれる。二次入力に対する二次銅損の比がすべり。",
        formula = "P_2 = P_o ÷ (1 − s)\nP_c = sP_2",
        substitution = "P_2 = {P_o} ÷ (1 − {s/100})\nP_c = {s/100} × P_2",
        extraSymbols = "P_2　二次入力 [kW]",
        reviewStatus = ReviewStatus.verified,
    ),
    template(
        "D3-M33-2", Subject.MACHINES, "誘導機", "誘導電動機のトルク",
        "誘導電動機を定常運転させ、軸での出力と回転速度を測った。軸の平均トルクを求める。",
        given = """
        P_o|軸出力|kW|7.5 11 15 18.5
        N|回転速度|min⁻¹|720 865 960 1150 1440 1740 2850 3450
        """,
        answer = "軸トルク",
        steps = """
        w|rad/s|2*pi*N/60
        T|N·m|P_o*1000/w
        """,
        errors = """
        T*2|回転角を1回転π radとした。
        T/(2*pi)|回転速度を角速度に直す際に2πを2回掛けた。
        T*pi|回転角を1回転2 radとした。
        """,
        conversion = "1 kW = 1,000 W、1 min = 60 s、1回転 = 2π rad。πは3.14で計算してもよい。",
        note = "角速度ωは毎秒当たりの角度。軸出力を角速度で割る。",
        formula = "ω = 2πN ÷ 60\nT = P_o ÷ ω",
        substitution = "ω = 2 × π × {N} ÷ 60\nT = {P_o*1000} ÷ ω",
        extraSymbols = "ω　角速度 [rad/s]\nπ　円周率 [無次元]",
        reviewStatus = ReviewStatus.verified,
    ),
    template(
        "D3-M34", Subject.MACHINES, "変圧器", "部分負荷での変圧器効率",
        "変圧器を定格の一部の負荷で運転する。鉄損は負荷によらず、銅損は負荷率の2乗に比例するとする。",
        given = """
        S|定格容量|kV·A|50 60 75
        a|負荷率|%|35 45 55 65
        c|負荷の力率||0.8 0.9 1
        P_i|鉄損|kW|0.5 0.65 0.8
        P_c|全負荷銅損|kW|1.5 1.8 2.2
        """,
        answer = "変圧器の効率",
        steps = """
        P|kW|(a/100)*S*c
        L|kW|P_i+(a/100)^2*P_c
        eta|%|100*P/(P+L)
        """,
        errors = """
        100*P/(P+P_i+P_c)|銅損に全負荷の値を使った。
        100*P/(P+P_i+(a/100)*P_c)|銅損を負荷率の1乗に比例させた。
        100*P/(P+(a/100)^2*P_c)|鉄損を無視した。
        100*P/(P+P_i)|銅損を無視した。
        100*P/(P+L+(a/100)^2*P_c)|部分負荷での銅損を2回足した。
        """,
        conversion = "負荷率を100で割って比にし、効率の値を100倍して%に戻す。",
        note = "分母は入力電力。出力電力に鉄損と、その負荷での銅損を加える。",
        formula = "P = αS cos θ\nL = P_i + α²P_c\nη = P ÷ (P + L)",
        substitution = "P = {a/100} × {S} × {c}\nL = {P_i} + {a/100}² × {P_c}\nη = P ÷ (P + L)。%へは100倍する。",
        gap = 0.007,
        range = 0.0..99.999999,
        extraSymbols = "P　負荷への有効出力 [kW]\nL　鉄損と銅損の合計 [kW]",
        reviewStatus = ReviewStatus.verified,
    ),
    template(
        "D3-M35", Subject.MACHINES, "変圧器", "最大効率となる負荷",
        "負荷力率を一定のまま変圧器の負荷を変えて運転する。鉄損は一定、銅損は負荷率の2乗に比例するものとする。",
        given = """
        S|定格容量|kV·A|50 75 100 150
        P_i|鉄損|W|200 300 400
        P_c|全負荷銅損|W|900 1200 1500
        """,
        answer = "効率が最大になる負荷容量",
        steps = """
        a||sqrt(P_i/P_c)
        S_m|kV·A|S*a
        """,
        errors = """
        S*P_i/P_c|負荷率を出す際に平方根を取らなかった。
        S*sqrt(P_i/(P_c+P_i))|全負荷銅損の代わりに全負荷の総損失を使った。
        S*sqrt(P_c/P_i)|鉄損と全負荷銅損の比を逆にした。
        S|定格負荷で必ず効率が最大になると考えた。
        """,
        conversion = "鉄損と銅損をWでそろえて比を取る。",
        note = "鉄損と銅損が等しくなる点が最大効率点。負荷率の2乗が鉄損÷全負荷銅損になる。",
        formula = "S_m = S√(P_i ÷ P_c)",
        substitution = "S_m = {S} × √({P_i} ÷ {P_c})",
        reviewStatus = ReviewStatus.verified,
    ),
    template(
        "D3-M36", Subject.MACHINES, "変圧器", "電圧変動率",
        "負荷の力率が遅れの変圧器で、百分率抵抗降下と百分率リアクタンス降下が分かっている。遅れ力率の場合の近似式を使う。",
        given = """
        p|百分率抵抗降下|%|0.8 1 1.5 2
        q|百分率リアクタンス降下|%|3 4 5 6
        c|力率||0.8 0.6 0.9
        s|位相角の正弦||=0.6 0.8 0.436
        """,
        answer = "定格負荷での電圧変動率",
        steps = """
        A|%|p*c
        B|%|q*s
        e|%|A+B
        """,
        errors = """
        p*s+q*c|余弦と正弦を入れ替えた。
        p+q|位相角の影響を含めず単純に足した。
        A|リアクタンス降下の寄与を落とした。
        B|抵抗降下の寄与を落とした。
        """,
        conversion = "降下は%のまま計算する。",
        note = "遅れ力率の一次近似。進み負荷の場合はリアクタンス項の符号が逆になる。",
        formula = "ε ≈ p cos θ + q sin θ",
        substitution = "ε ≈ {p} × {c} + {q} × {s}",
        reviewStatus = ReviewStatus.verified,
    ),
    template(
        "D3-M37", Subject.MACHINES, "同期機", "短絡比と同期インピーダンス",
        "Y結線の三相同期発電機について、定格三相容量、定格線間電圧と短絡比が分かっている。電機子抵抗を無視する近似を用いる。",
        given = """
        V|定格線間電圧|kV|3.3 6.6 11
        S|定格三相容量|MV·A|3 5 8 10
        K_s|短絡比||0.6 0.7 0.8 0.85
        """,
        answer = "1相の同期インピーダンスの大きさ",
        steps = """
        Z_b|Ω|V^2/S
        Z_s|Ω|Z_b/K_s
        """,
        errors = """
        Z_b*K_s|短絡比で割らず掛けた。
        Z_b|短絡比を含めなかった。
        Z_s/sqrt(3)|電圧と容量を線間値と三相値で扱ったあと、さらに√3で割った。
        Z_s*3|三相容量を1相分に直す一方で線間電圧をそのまま使った。
        """,
        conversion = "1 kV² ÷ 1 MV·A = 1 Ω。",
        note = "短絡比は定格電圧に相当する界磁電流での短絡電流を定格電流で割った値。同期インピーダンスは基準値÷短絡比。",
        formula = "Z_s ≈ V² ÷ (SK_s)",
        substitution = "Z_s ≈ {V}² ÷ ({S} × {K_s})",
        reviewStatus = ReviewStatus.verified,
    ),
    template(
        "D3-M38", Subject.MACHINES, "電動機応用", "巻上機の電動機出力",
        "巻上機で荷を一定速度で垂直に上げる。加速とおもりのつり合いは考えず、伝達機構の効率を用いる。重力加速度は9.8 m/s²とする。",
        given = """
        m|荷の質量|kg|400 600 800 1000
        v|巻上速度|m/min|12 18 24 30
        eta|伝達効率|%|72 78 84 88
        """,
        answer = "必要な電動機の軸出力",
        steps = """
        U|m/s|v/60
        P|kW|m*9.8*U/(eta/100)/1000
        """,
        errors = """
        m*9.8*U/1000|伝達機構の損失を含めなかった。
        m*9.8*U*(eta/100)/1000|必要な軸出力を求めるのに効率を掛けた。
        P/9.8|kgで与えられた質量を、そのままNの荷重として使った。
        P/(eta/100)|伝達効率で2回割った。
        """,
        conversion = "1 m/min = 1/60 m/s、1 kW = 1,000 W、1% = 0.01。",
        note = "荷に必要な動力は重力と速度の積。電動機側では伝達効率で割る。",
        formula = "P = mgv ÷ η",
        substitution = "P = {m} × 9.8 × {v/60} ÷ {eta/100} [W]",
        extraSymbols = "g　重力加速度 [m/s²]",
        reviewStatus = ReviewStatus.verified,
    ),
    template(
        "D3-M39", Subject.MACHINES, "電動機応用", "ポンプの電動機出力",
        "設備の冷却水をポンプで循環させる。全揚程とポンプ効率が分かっており、ポンプの所要軸動力に指定の余裕係数を掛ける。水の動力の係数は9.8を使う。",
        given = """
        Q|流量|m³/min|3 4.5 6 9
        H|全揚程|m|20 25 30 35
        eta|ポンプ効率|%|68 74 80
        k|余裕係数||1.15 1.2 1.25
        """,
        answer = "余裕を見込んだ電動機の軸出力",
        steps = """
        q|m³/s|Q/60
        P|kW|9.8*q*H*k/(eta/100)
        """,
        errors = """
        9.8*q*H/(eta/100)|出力に余裕係数を掛けなかった。
        9.8*q*H*k*(eta/100)|ポンプ効率で割らず掛けた。
        9.8*q*H*k|ポンプの損失を含めなかった。
        9.8*q*H/((eta/100)*k)|余裕係数を掛けずに割った。
        """,
        conversion = "1 m³/min = 1/60 m³/s、1% = 0.01。換算後のQを使うと9.8QHはkW。",
        note = "ポンプ軸動力を計算したあとで余裕係数を掛ける。電動機の電気入力とは区別する。",
        formula = "P = 9.8QHk ÷ η",
        substitution = "P = 9.8 × {Q/60} × {H} × {k} ÷ {eta/100}",
        reviewStatus = ReviewStatus.verified,
    ),
    template(
        "D3-M40", Subject.MACHINES, "照明", "平均照度",
        "作業室に同じ光源を複数取り付けた。照明率と保守率を見込んで、作業面の平均照度を求める。",
        given = """
        F|光源1個の全光束|lm|1800 2400 3200
        N|光源の個数|個|8 10 12 16
        U|照明率||0.5 0.6 0.7
        M|保守率||0.75 0.8 0.85
        A|作業面の面積|m²|32 40 50
        """,
        answer = "作業面の平均照度",
        steps = """
        F_u|lm|F*N*U*M
        E|lx|F_u/A
        """,
        errors = """
        F*N*U/A|保守率を掛けなかった。
        F*N*M/A|照明率を掛けなかった。
        F*N*U/(M*A)|保守率を掛けずに割った。
        F*N/A|照明率と保守率を両方省いた。
        """,
        conversion = "1 lx = 1 lm/m²。",
        note = "照明率と保守率を掛けた有効光束を作業面の面積で割る。",
        formula = "E = FNUM ÷ A",
        substitution = "E = {F} × {N} × {U} × {M} ÷ {A}",
        reviewStatus = ReviewStatus.verified,
    ),
    template(
        "D3-M41", Subject.MACHINES, "パワーエレクトロニクス", "単相サイリスタブリッジ",
        "4個すべてにサイリスタを使う単相全制御ブリッジを運転する。平滑用リアクトルにより電流は連続とし、転流の重なりや素子の電圧降下を無視する。係数 2√2/π は0.9とする。",
        given = """
        V|交流入力の実効値|V|100 110 120 200
        c|点弧角の余弦||0.4 0.45 0.5 0.55 0.6 0.65 0.7 0.75
        """,
        answer = "直流側の平均電圧",
        steps = """
        V_0|V|0.9*V
        V_d|V|V_0*c
        """,
        errors = """
        V_0*(1+c)/2|半制御ブリッジの式を使った。
        0.45*V*c|半波と同じ0.45を使った。
        V_0|点弧角の影響を入れなかった。
        V_0*c*sqrt(2)|入力を波高値にしたうえで実効値用の係数を掛けた。
        """,
        conversion = "入力は実効値のVでそのまま使う。0.9に波高値換算が含まれる。",
        note = "点弧角の余弦を掛けるのは、全制御ブリッジで直流電流が連続する場合。",
        formula = "V_d = 0.9V cos α",
        substitution = "V_d = 0.9 × {V} × {c}",
        reviewStatus = ReviewStatus.verified,
    ),
    template(
        "D3-M42-2", Subject.MACHINES, "パワーエレクトロニクス", "昇圧チョッパ",
        "理想素子で構成した昇圧チョッパを定常状態で運転する。インダクタの電流は連続とし、出力電圧の脈動は無視する。",
        given = """
        E|入力の直流電圧|V|12 18 24 36
        d|スイッチのオン時間の割合||0.30 0.35 0.40 0.45 0.55 0.60 0.65 0.70 0.75
        """,
        answer = "出力電圧",
        steps = """
        u||1-d
        V_o|V|E/u
        """,
        errors = """
        E/d|オフ時間の割合の代わりにオン時間の割合で割った。
        d*E|降圧チョッパの式を使った。
        E*(1+d)|オン時間の割合の分だけ電圧が増えると考えた。
        E|昇圧がないと考えた。
        """,
        note = "インダクタの平均電圧は0。分母にはスイッチがオフである時間の割合を使う。",
        formula = "V_o = E ÷ (1 − d)",
        substitution = "V_o = {E} ÷ (1 − {d})",
        reviewStatus = ReviewStatus.verified,
    ),
)
