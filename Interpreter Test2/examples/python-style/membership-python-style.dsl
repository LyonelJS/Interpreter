items = ["a", "b", "c"]
x = "b"
if x in items:
    print "found in if"

y = "a"
while y in items:
    print "in loop: " + y
    y = "z"

print ("x" in ["x", "y"])
