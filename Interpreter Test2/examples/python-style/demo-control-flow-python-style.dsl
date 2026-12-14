// demo-control-flow-python-style.dsl - if / else if / else, while, for, for-each

// if / else if / else chain
score = 85
if score >= 90:
    print "Grade A"
elif score >= 80:
    print "Grade B"
elif score >= 70:
    print "Grade C"
else:
    print "Grade F"

// Nested if
n = 14
if n % 2 == 0:
    if n > 10:
        print "Even and greater than 10"
    else:
        print "Even and small"
else:
    print "Odd"

// while loop (no break/continue in this language)
i = 0
total = 0
while i < 5:
    total += i
    i += 1
print "Sum 0..4 = " + total

// Numeric for loop: both bounds are inclusive
for k = 1, 3:
    print "for " + k

// for-each loop over a list
fruits = ["apple", "banana", "cherry"]
for fruit in fruits:
    print "I like " + fruit

// Looping over range() with a negative step
for down in range(5, 0, -1):
    print "Countdown: " + down
