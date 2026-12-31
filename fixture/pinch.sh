# pinch.sh Y_CENTER(0..32767): إصبعان يتباعدان أفقياً، وتبقى الأصابع إن كان $2=hold
D=$(getevent -lp 2>/dev/null | grep -B1 'virtio_input_multi_touch_1"' | grep -o '/dev/input/event[0-9]*' | head -1); [ -z "$D" ] && D=$(getevent -lp 2>/dev/null | grep -B1 'virtio_input_multi_touch' | grep -o '/dev/input/event[0-9]*' | head -1); echo "dev $D"
e(){ sendevent $D $1 $2 $3; }
e 3 47 0; e 3 57 11; e 3 53 14000; e 3 54 $1; e 3 58 1024; e 3 47 1; e 3 57 12; e 3 53 18500; e 3 54 $1; e 3 58 1024; e 1 330 1; e 0 0 0
i=0; while [ $i -lt 12 ]; do i=$((i+1)); e 3 47 0; e 3 53 $((14000-i*600)); e 3 47 1; e 3 53 $((18500+i*600)); e 0 0 0; done
[ "$2" = hold ] && sleep 4
e 3 47 0; e 3 57 -1; e 3 47 1; e 3 57 -1; e 1 330 0; e 0 0 0
