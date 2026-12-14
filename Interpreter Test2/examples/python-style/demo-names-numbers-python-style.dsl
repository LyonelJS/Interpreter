// demo-names-numbers-python-style.dsl - names with underscores, big numbers, slicing

shopping_list = ["milk", "eggs", "rice", "tea"]
max_items = 3
print shopping_list[0:max_items]

// Big results print in full
big_number = 100000 * 100000
print big_number
print 2 * 1000000000
print 7 / 2

// Slices: start:end:step, negative values count from the end
numbers = [0, 1, 2, 3, 4, 5, 6, 7, 8, 9]
print numbers[2:5]
print numbers[:3]
print numbers[7:]
print numbers[::3]
print numbers[-3:]
print numbers[::-1]
print numbers[8:2:-2]
