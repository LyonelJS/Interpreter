// demo-lists-python-style.dsl - list literals, indexing, slicing, methods, membership

nums = [10, 20, 30, 40, 50]
print nums
print nums[0]
print nums[2]

// Slicing: list[start:end:step]
print nums[0:3]
print nums[2:]
print nums[:2]
print nums[0:5:2]
print nums[1:4]
print nums[4:0:-1]
print nums[-3:]
print nums[:-2]

// List size
print nums.size()
print [1, 2, 3].size()

// List methods: append, pop, remove
stack = []
stack.append("a")
stack.append("b")
stack.append("c")
print stack
print stack.pop()
print stack
stack.remove("a")
print stack

// Index assignment, including compound assignment on an element
nums[0] = 99
print nums
nums[1] += 5
print nums

// Nested lists and nested indexing
matrix = [
    [1, 2, 3],
    [4, 5, 6],
    [7, 8, 9]
]
print matrix
print matrix[1]
print matrix[1][2]
matrix[0][0] = 100
print matrix

// Empty and mixed-type lists
print []
print ["text", 1, True]

// Membership test with 'in'
fruits = ["apple", "banana"]
print "apple" in fruits
print "cherry" in fruits
print not ("cherry" in fruits)
print 3 in range(1, 5)

// Concatenating a list into a string
print "The list is: " + nums
