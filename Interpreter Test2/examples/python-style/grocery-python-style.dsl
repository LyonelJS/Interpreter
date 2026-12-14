print "Grocery List App"
grocery = []

choice = input("Choose an action (1: add, 2: show, 3: remove, 4: exit): ")

while choice != "4":
    if choice == "1":
        item = input("Enter the item to add: ")
        grocery.append(item)
        print "Added item: " + item
    elif choice == "2":
        num = 0
        if grocery.size() > 0:
            print "Your grocery list: "
            for i in grocery:
                num += 1
                print num + ". "+ i
        else:
            print "Your list is empty"
    elif choice == "3":
        item = input("Enter the item to remove: ")
        if item in grocery:
            grocery.remove(item)
            print "Removed item: " + item
        else:
            print item + " not in grocery List"
    else:
        print "Invalid choice. Please try again."
    choice = input("Choose an action (1: add, 2: show, 3: remove, 4: exit): ")

print "Goodbye!"
