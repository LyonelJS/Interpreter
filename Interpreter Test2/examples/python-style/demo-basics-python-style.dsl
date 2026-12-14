// demo-basics-python-style.dsl - literals, arithmetic, strings, booleans, variables
// Lines starting with // are comments.

// Integer and floating-point literals
whole = 42
fraction = 2.5
pi = 3.14159

print whole
print fraction
print pi
print "a plain string"
print True
print False

// Arithmetic follows standard precedence: * / % bind tighter than + -
print 2 + 3 * 4
print (2 + 3) * 4
print 10 - 4 / 2
print 7 / 2
print 7 % 2

// Unary operators
print -5
print -pi
print +3

// Compound assignment operators
count = 10
count += 5
print count
count -= 3
print count
count *= 2
print count
count /= 4
print count

// String concatenation; numbers are converted to text automatically
name = "Ada"
age = 36
print "Name: " + name
print name + " is " + age + " years old"

// Comparison operators produce booleans
print 3 < 5
print 3 <= 3
print 10 > 42
print 5 == 5
print 5 != 5
print 1 == 1.0

// Logical operators
print True and False
print True or False
print not True
print (3 < 5) and (2 > 1)
