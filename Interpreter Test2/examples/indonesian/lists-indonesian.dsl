x = 1+3
cetak "Number x is : " + x

nums = [10, 20, 30, 40, 50]
cetak nums[1:4]
cetak nums[:3]
cetak nums[2:]
cetak nums[0:5:2]

nums = [1, 2, 3]
nums.append(4)
cetak(nums)
nums.remove(2)
cetak(nums)
cetak(nums.size())
last = nums.pop()
cetak(last)
cetak(nums)

nums = [10, 20, 30, 40, 50]
cetak "Initial list: " + nums
cetak "First element: " + nums[0]
cetak "Third element: " + nums[2]

nums[1] = 25
cetak "Modified list: " + nums
cetak "Second element: " + nums[1]

matrix = [
    [1, 2, 3],
    [4, 5, 6],
    [7, 8, 9]
]
cetak "Matrix: " + matrix
cetak "Element at matrix[1][2]: " + matrix[1][2]
