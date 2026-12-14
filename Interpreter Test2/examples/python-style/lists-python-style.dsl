x = 1+3
print "Number x is : " + x

nums = [10, 20, 30, 40, 50]
print nums[1:4]
print nums[:3]
print nums[2:]
print nums[0:5:2]

nums = [1, 2, 3]
nums.append(4)
print(nums)
nums.remove(2)
print(nums)
print(nums.size())
last = nums.pop()
print(last)
print(nums)

nums = [10, 20, 30, 40, 50]
print "Initial list: " + nums
print "First element: " + nums[0]
print "Third element: " + nums[2]

nums[1] = 25
print "Modified list: " + nums
print "Second element: " + nums[1]

matrix = [
    [1, 2, 3],
    [4, 5, 6],
    [7, 8, 9]
]
print "Matrix: " + matrix
print "Element at matrix[1][2]: " + matrix[1][2]
