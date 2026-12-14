// demo-objects-indonesian.dsl - objects keep their own fields, and methods can call each other

kelas Basket
    owner = "nobody"
    items = []

    fungsi init(name)
        owner = name

    fungsi add(item)
        items.append(item)
        report()

    fungsi report()
        cetak owner + " has " + items.size() + " item(s): " + items

a = Basket("Ana")
b = Basket("Budi")
a.add("apple")
a.add("pear")
b.add("bread")

// Each object has its own list, even though both started from the same default
cetak a.items
cetak b.items

// Fields can be read and changed from outside, and through a variable holding the object
b.owner = "Budi S."
cetak b.owner
basket = a
cetak basket.owner
