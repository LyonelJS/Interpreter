// demo-objects-python-style.dsl - objects keep their own fields, and methods can call each other

class Basket:
    owner = "nobody"
    items = []

    def init(name):
        owner = name

    def add(item):
        items.append(item)
        report()

    def report():
        print owner + " has " + items.size() + " item(s): " + items

a = Basket("Ana")
b = Basket("Budi")
a.add("apple")
a.add("pear")
b.add("bread")

// Each object has its own list, even though both started from the same default
print a.items
print b.items

// Fields can be read and changed from outside, and through a variable holding the object
b.owner = "Budi S."
print b.owner
basket = a
print basket.owner
