// demo-input-indonesian.dsl - reading user input with input(), int() and float()
// When run headless, feed answers through demo-input.stdin.
//
// NOTE (environment quirk): when stdin is a pipe rather than a real console,
// Java's default stdin charset can turn the first character into '?', so the
// first answer starts with '?'. Output is still correct; running in the Swing
// GUI avoids this entirely.

name = input("What is your name? ")
cetak "Hello, " + name + "!"

age = int(input("How old are you? "))
cetak "Next year you will be " + (age + 1) + "."

price = float(input("Price of the item? "))
qty = int(input("How many? "))
total = price * qty
cetak "Total: " + total
