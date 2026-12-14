// demo-lists-indonesian.dsl - list literals, indexing, slicing, methods, membership

nums = [10, 20, 30, 40, 50]
cetak nums
cetak nums[0]
cetak nums[2]

// Slicing: list[start:end:step]
cetak nums[0:3]
cetak nums[2:]
cetak nums[:2]
cetak nums[0:5:2]
cetak nums[1:4]
cetak nums[4:0:-1]
cetak nums[-3:]
cetak nums[:-2]

// List size
cetak nums.size()
cetak [1, 2, 3].size()

// List methods: append, pop, remove
stack = []
stack.append("a")
stack.append("b")
stack.append("c")
cetak stack
cetak stack.pop()
cetak stack
stack.remove("a")
cetak stack

// Index assignment, including compound assignment on an element
nums[0] = 99
cetak nums
nums[1] += 5
cetak nums

// Nested lists and nested indexing
matrix = [
    [1, 2, 3],
    [4, 5, 6],
    [7, 8, 9]
]
cetak matrix
cetak matrix[1]
cetak matrix[1][2]
matrix[0][0] = 100
cetak matrix

// Empty and mixed-type lists
cetak []
cetak ["text", 1, benar]

// Membership test with 'in'
fruits = ["apple", "banana"]
cetak "apple" dalam fruits
cetak "cherry" dalam fruits
cetak tidak ("cherry" dalam fruits)
cetak 3 dalam range(1, 5)

// Concatenating a list into a string
cetak "The list is: " + nums
