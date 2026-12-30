# BookWriter vocabulary input — exact sample schema

This format mirrors the vocabulary tables in the supplied Word sample files. Every entry must contain **all seven columns**. No field is optional.

## Required columns and exact order

| # | Column header | Required content |
|---:|---|---|
| 1 | شماره | Positive integer, starting at 1 and increasing by 1 |
| 2 | English | English word or phrase |
| 3 | IPA | IPA transcription between slashes |
| 4 | تلفظ فارسی | Persian-script pronunciation guide |
| 5 | معنی فارسی | Persian meaning |
| 6 | Example | A complete English example sentence |
| 7 | معنی مثال | Persian translation of that exact example |

The first line must contain these exact headers, separated by real Tab characters:

~~~tsv
شماره	English	IPA	تلفظ فارسی	معنی فارسی	Example	معنی مثال
~~~

Every following non-empty line must contain exactly seven populated fields. Numbering must start at 1 and continue without gaps. Empty cells, missing columns, Markdown tables, and incomplete rows are rejected during import.

## Example

~~~tsv
شماره	English	IPA	تلفظ فارسی	معنی فارسی	Example	معنی مثال
1	mango	/ˈmæŋɡoʊ/	مَنگو	انبه	She peels the mango.	او انبه را پوست می‌گیرد.
2	grapes	/ɡreɪps/	گرِیپس	انگور	She washes the grapes.	او انگورها را می‌شوید.
~~~

## AI instruction to copy

~~~text
هر واژه را دقیقاً در یک سطر TSV بنویس و ستون‌ها را با یک کاراکتر واقعی Tab جدا کن.
سطر اول باید دقیقاً همین سرستون‌ها و همین ترتیب را داشته باشد:
شماره | English | IPA | تلفظ فارسی | معنی فارسی | Example | معنی مثال
هر هفت ستون برای تک‌تک واژه‌ها اجباری است؛ هیچ مقدار یا ستونی را خالی نگذار:
۱) شماره، ۲) متن انگلیسی، ۳) آوانگاری IPA، ۴) تلفظ فارسی، ۵) معنی فارسی،
۶) مثال کامل انگلیسی، ۷) ترجمهٔ فارسی همان مثال.
شماره‌گذاری را از ۱ آغاز کن و برای هر ردیف یکی افزایش بده.
فقط TSV خام خروجی بده؛ بدون توضیح، فهرست Markdown، جدول Markdown یا حصار کد.
~~~

Import a .tsv file, or paste TSV into BookWriter and enable the vocabulary TSV option. The app validates all seven fields before importing. In DOCX/PDF exports, imported vocabulary entries retain their seven-column structure.
