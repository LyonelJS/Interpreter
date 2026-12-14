// demo-scoping-indonesian.dsl - where variables live
// Variables belong to the function (or the program) they are assigned in.
// An if/while/for block does not start a new scope, so changes inside it are kept.

x = 1
jika x == 1
    x = 5
    y = 7
cetak x          // 5: the change made inside the if is kept
cetak y          // 7: a variable first set inside a block is still there afterwards

total = 0
untuk n dalam [1, 2, 3]
    total += n
cetak total      // 6
cetak n          // 3: the loop variable keeps its last value

untuk i = 1, 4
    total += i
cetak total      // 16

// A function has its own scope: assigning inside it does not change the outer variable
count = 10
fungsi setLocal()
    count = 99
    kembalikan count
cetak setLocal() // 99
cetak count      // 10

// A function can read variables from where it was defined (lexical scope)
greeting = "Hello"
fungsi greet(name)
    kembalikan greeting + ", " + name
cetak greet("Ana")

// Counted loops work with computed bounds
size = 4
untuk k = 1, size - 1
    cetak k * k
