# Ingredient icons

**Rule (Bhavya, 2026-12-15): every new ingredient gets an icon in this style, in the same change.**
Vegetable, dal, dairy, masala, staple: all of them. `IngredientIconsTest` fails until the icon exists.

The icons land in `app/src/main/assets/pictures/ingredients/<ingredient id>.webp`. The app finds them by file name.
The app itself does not use this `design` folder.

## With Claude Code (or any AI that can write code)
1. Add the ingredient to `recipes.json`.
2. Add its drawing to `draw.py` (the top of the file says how; copy the one that looks most like it).
3. In this folder: `python draw.py` (makes only the missing ones; needs Pillow: `python -m pip install pillow`).
4. Look at the picture, big and small. Same glossy look? Recognisable without its name?

## By hand, without code
Any square picture with a **see-through background**, about 192 x 192, emoji style (not a photo), saved as
`<ingredient id>.webp` or `.png` in the folder above. It must be free to use: good source is Microsoft
**Fluent Emoji** (github.com/microsoft/fluentui-emoji, folder `assets/<name>/3D`, MIT licence), or draw it in Canva.
From somewhere else? Write the source and licence in `Vault/13 Things to Remember.md`.

`fluent/` holds the Fluent Emoji used so far (MIT, licence text: `app/src/main/assets/pictures/LICENSE-fluent-emoji.txt`).
