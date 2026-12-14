cetak "Grocery List App"
grocery = []

choice = input("Choose an action (1: add, 2: show, 3: remove, 4: exit): ")

selama choice != "4"
    jika choice == "1"
        item = input("Enter the item to add: ")
        grocery.append(item)
        cetak "Added item: " + item
    lainjika choice == "2"
        num = 0
        jika grocery.size() > 0
            cetak "Your grocery list: "
            untuk i dalam grocery
                num += 1
                cetak num + ". "+ i
        lainnya
            cetak "Your list is empty"
    lainjika choice == "3"
        item = input("Enter the item to remove: ")
        jika item dalam grocery
            grocery.remove(item)
            cetak "Removed item: " + item
        lainnya
            cetak item + " not in grocery List"
    lainnya
        cetak "Invalid choice. Please try again."
    choice = input("Choose an action (1: add, 2: show, 3: remove, 4: exit): ")

cetak "Goodbye!"
