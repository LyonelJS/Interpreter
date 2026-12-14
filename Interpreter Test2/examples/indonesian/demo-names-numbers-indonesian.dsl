// demo-names-numbers-indonesian.dsl - names with underscores, big numbers, slicing

shopping_list = ["milk", "eggs", "rice", "tea"]
max_items = 3
cetak shopping_list[0:max_items]

// Big results print in full
big_number = 100000 * 100000
cetak big_number
cetak 2 * 1000000000
cetak 7 / 2

// Slices: start:end:step, negative values count from the end
numbers = [0, 1, 2, 3, 4, 5, 6, 7, 8, 9]
cetak numbers[2:5]
cetak numbers[:3]
cetak numbers[7:]
cetak numbers[::3]
cetak numbers[-3:]
cetak numbers[::-1]
cetak numbers[8:2:-2]
