<img src="screenshots/icon-512.png" width="96" alt="">

# Recipes

A recipe book: save recipes from their pages or type them in, then cook one step at a time. For the [Mudita Kompakt](https://mudita.com/products/kompakt/) and other E Ink devices with Android 11 or later.

| | | | |
|---|---|---|---|
| ![The recipe list](screenshots/1-list.png) | ![A recipe with ingredients ticked](screenshots/2-recipe.png) | ![Cook mode](screenshots/3-cook.png) | ![Settings](screenshots/4-settings.png) |

## Features

- **Save from a page:** share a recipe page to the app and it keeps the words.
- **Paste or type:** paste recipe text, or fill in the form as on a card.
- **Cook mode:** one step to a screen in large type, with timers for the times it names.
- **Servings:** change how many it serves and the amounts follow.
- **Shopping list:** send the unticked ingredients to Memo or another app.
- **Find it:** search names and ingredients.
- **Nextcloud:** sync with your own server, in the folder Nextcloud Cookbook uses.
- **Your files:** save every recipe to one file and bring it back.

Everything it does, in detail: [the guide](docs/GUIDE.md).

## Good to know

- Some sites refuse anything that is not a browser. Copy the recipe text and paste it instead.
- Scaling is arithmetic, and rounded amounts are near, not exact.
- Android does not back the app up. Save your recipes to a file before you uninstall.

## Install

Download [kondate.apk](https://github.com/wanderwildwood/kondate/releases/latest/download/kondate.apk) and open it on the phone. For updates, use [InkWell](https://github.com/kongeskog/inkwell) or [Obtainium](https://github.com/ImranR98/Obtainium).

## Privacy

Recipes collects nothing about you. It goes online only to fetch a recipe page you give it, and to sync with your own Nextcloud once you sign in. The full list is in the [privacy policy](PRIVACY.md).

## Building

```
./gradlew assembleRelease
```

Without a signing key of your own in `signing/`, the APK comes out unsigned.

## Credits and license

Built with Mudita's [MMD](https://github.com/mudita/MMD). Icons from Material Symbols (Apache 2.0). The letters and page dots beside long lists are adapted from inkOS by gezimos (GPL-3.0).

[GPL-3.0-only](LICENSE). Questions and ideas: [Discord](https://discord.gg/UMW8yJg7dQ).
