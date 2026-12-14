// demo-basics-indonesian.dsl - literals, arithmetic, strings, booleans, variables
// Lines starting with // are comments.

// Integer and floating-point literals
whole = 42
fraction = 2.5
pi = 3.14159

cetak whole
cetak fraction
cetak pi
cetak "a plain string"
cetak benar
cetak salah

// Arithmetic follows standard precedence: * / % bind tighter than + -
cetak 2 + 3 * 4
cetak (2 + 3) * 4
cetak 10 - 4 / 2
cetak 7 / 2
cetak 7 % 2

// Unary operators
cetak -5
cetak -pi
cetak +3

// Compound assignment operators
count = 10
count += 5
cetak count
count -= 3
cetak count
count *= 2
cetak count
count /= 4
cetak count

// String concatenation; numbers are converted to text automatically
name = "Ada"
age = 36
cetak "Name: " + name
cetak name + " is " + age + " years old"

// Comparison operators produce booleans
cetak 3 < 5
cetak 3 <= 3
cetak 10 > 42
cetak 5 == 5
cetak 5 != 5
cetak 1 == 1.0

// Logical operators
cetak benar dan salah
cetak benar atau salah
cetak tidak benar
cetak (3 < 5) dan (2 > 1)
