// error-runtime-indonesian.dsl - errors that can only be found while the program runs
numbers = [1, 2, 3]
cetak "before the error"
cetak numbers[5]
cetak "this line is never reached"
