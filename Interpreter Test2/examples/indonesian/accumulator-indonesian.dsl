kelas Accumulator
    fungsi init(initialSum, initialLimit)
        sum = initialSum
        limit = initialLimit

    fungsi add(val)
        sum += val

    fungsi getSum()
        kembalikan sum

    fungsi reachedLimit()
        jika sum >= limit
            kembalikan benar
        lainnya
            kembalikan salah

fungsi accumulateTest()
    acc = Accumulator(0, 50)
    num = 5
    flag = benar
    selama tidak acc.reachedLimit()
        jika flag dan num < 10
            acc.add(num)
            cetak "Added " + num + ", sum: " + acc.getSum()
        lainnya
            acc.add(num + 2)
            cetak "Added " + (num + 2) + ", sum: " + acc.getSum()
        num += 3

accumulateTest()
