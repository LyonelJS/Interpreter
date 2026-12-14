// demo-control-flow-indonesian.dsl - if / else if / else, while, for, for-each

// if / else if / else chain
score = 85
jika score >= 90
    cetak "Grade A"
lainjika score >= 80
    cetak "Grade B"
lainjika score >= 70
    cetak "Grade C"
lainnya
    cetak "Grade F"

// Nested if
n = 14
jika n % 2 == 0
    jika n > 10
        cetak "Even and greater than 10"
    lainnya
        cetak "Even and small"
lainnya
    cetak "Odd"

// while loop (no break/continue in this language)
i = 0
total = 0
selama i < 5
    total += i
    i += 1
cetak "Sum 0..4 = " + total

// Numeric for loop: both bounds are inclusive
untuk k = 1, 3
    cetak "for " + k

// for-each loop over a list
fruits = ["apple", "banana", "cherry"]
untuk fruit dalam fruits
    cetak "I like " + fruit

// Looping over range() with a negative step
untuk down dalam range(5, 0, -1)
    cetak "Countdown: " + down
