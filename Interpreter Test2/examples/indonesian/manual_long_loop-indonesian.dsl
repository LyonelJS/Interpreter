// manual_long_loop-indonesian.dsl - a loop of a million steps: press Stop while it runs to cancel it
cetak "Starting long loop..."
i = 0
selama i < 1000000
    i += 1
    jika i % 50000 == 0
        cetak i
cetak "Done"
