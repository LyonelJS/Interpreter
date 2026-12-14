// algo-fizzbuzz-indonesian.dsl - the classic FizzBuzz: if / else if chains and the % operator

untuk i = 1, 15
    jika i % 15 == 0
        cetak "FizzBuzz"
    lainjika i % 3 == 0
        cetak "Fizz"
    lainjika i % 5 == 0
        cetak "Buzz"
    lainnya
        cetak i
