# BookWriter vocabulary input — compact TSV

**No header row. One entry per line. Columns are separated by a real Tab character.**

| Column | Meaning | Required |
|---|---|---|
| 1 | English word | Yes |
| 2 | Persian meaning | Yes |
| 3 | IPA pronunciation | No |
| 4 | English example | No |
| 5 | Persian translation of the example | No |

Example:

~~~tsv
apple	سیب	/ˈæp.əl/	I eat an apple.	من یک سیب می‌خورم.
borrow	قرض گرفتن
set	مجموعه		A set of keys.	یک دسته کلید
~~~

If later columns are used while an earlier optional field is empty, keep the empty field as two adjacent tab separators.

AI instruction to copy:

~~~text
هر خط یک واژه باشد و ستون‌ها با Tab جدا شوند. سربرگ ننویس.
ترتیب ستون‌ها: واژه انگلیسی | معنی فارسی | IPA | مثال انگلیسی | ترجمه مثال.
فقط دو ستون اول اجباری‌اند؛ ستون‌های بعدی را در صورت نداشتن خالی بگذار.
هیچ توضیح یا شماره‌گذاری اضافه نکن.
~~~

Import a .tsv file, or paste TSV into BookWriter and enable «ورودی واژگان TSV».
