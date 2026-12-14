// demo-logic-indonesian.dsl - and / or stop early (short-circuit evaluation)

values = [4, 9, 7]
i = 0
// "i < 3" is false at the end, so values[3] is never read (it would be out of range)
selama i < 3 dan values[i] > 0
    cetak "value " + values[i]
    i += 1
cetak "stopped at index " + i

fungsi loud(label, result)
    cetak "  checking " + label
    kembalikan result

cetak "false and ...:"
cetak loud("left", salah) dan loud("right", benar)
cetak "true or ...:"
cetak loud("left", benar) atau loud("right", salah)
cetak "true and ...:"
cetak loud("left", benar) dan loud("right", benar)

// in works with computed numbers and with text
half = 4 / 2
cetak half dalam [1, 2, 3]
cetak "ell" dalam "hello"
cetak tidak (5 dalam [1, 2])
