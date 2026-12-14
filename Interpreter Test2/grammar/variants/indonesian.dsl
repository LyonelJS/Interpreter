// Program yang ditulis dengan kata kunci bahasa Indonesia (grammar/variants/indonesian.ebnf)

fungsi faktorial(n)
    jika n <= 1
        kembalikan 1
    kembalikan n * faktorial(n - 1)

kelas Tabungan
    saldo = 0

    fungsi setor(jumlah)
        saldo += jumlah

    fungsi cukup(harga)
        kembalikan saldo >= harga

untuk i = 1, 5
    cetak "faktorial(" + i + ") = " + faktorial(i)

nilai = 75
jika nilai >= 80
    cetak "A"
lainjika nilai >= 70
    cetak "B"
lainnya
    cetak "C"

buah = ["apel", "mangga", "jeruk"]
untuk b dalam buah
    cetak b
cetak "mangga" dalam buah

t = Tabungan()
t.setor(50000)
cetak t.saldo
cetak t.cukup(30000) dan tidak t.cukup(90000)

hitung = 0
selama hitung < 3 atau salah
    hitung += 1
cetak hitung
