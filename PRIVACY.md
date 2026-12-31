# Privacy

Last updated 31 December 2026.

Recipes collects nothing about you and sends nothing anywhere of its own accord.

It goes online for two things. One is to fetch a recipe page whose address you shared with it or
typed into it. That one page is fetched, saying plainly that the request is from the app Recipes; no pictures or
scripts from it are fetched, and nothing about you or your recipes is sent with the request. The
site sees a request for its page from an app, and may refuse it; the app then offers pasted
text instead and does not try to get around the refusal. A recipe page is asked for over https
only: an address that starts with http is tried as https, and if the site does not answer that
way the app says so and nothing is sent in plain text.

Recipe text you paste, or share to Recipes from the browser, is read on the phone to make a draft
and is never sent anywhere. The clipboard is looked at only when you press Paste recipe text, and
what is marked there as private, such as a password, is left alone. If what you copied is a web
address, that page is read, as above.

The other is Nextcloud, and only once you have signed in to one in Settings: then your recipes are
synced with your own Nextcloud, in the folder Nextcloud Cookbook uses, and go nowhere else. The
app also asks Cookbook on that server which folder it uses, and after a sync asks it to look at
the folder again; neither carries anything but the request. Sign-in is on the server's own page
in your browser, which gives this phone an app password of its own; you can revoke it from the
server's security settings. Sync and sign-in go over https only: an address that starts with
http:// is refused, at home as anywhere else, and nothing is sent to it. Android is told the
same, so the app is not able to send plain http at all. Before you sign in, and after you sign out, nothing goes there.

It keeps, in its own private storage on the phone: your recipes, one small file each, which
ingredients you have ticked in each (never synced), whether the letters and page dots are shown
beside the list, whether dark mode is on, whether a wave goes to the next step, and, while you are signed in, the Nextcloud address, your login name, the app
password (sealed with a key held in the phone's keystore, not kept as plain text), and a note of what was last synced. None of it is backed up by the app, and uninstalling it removes all of it. Settings can
save every recipe to a file you choose, with the ingredients ticked in each, and bring recipes in
from one.

If Home (`com.wanderwildwood.iori`) is installed, Recipes asks it whether its dark switch is on,
so the two follow one switch. If Home is signed in to a
Nextcloud and you choose "Use the phone's Nextcloud account", Recipes also asks Home for that
account, after checking that the app answering really is Home, by its signing certificate. It keeps only that choice; the password stays Home's, is asked for when it is needed, and is let go when Home signs out.
It sends Home nothing.

If you turn on "Wave for the next step" in Settings, cook mode reads the phone's proximity sensor,
which tells only whether something is close to the top of the phone. It is read only while cook
mode is open in front of you, and nothing it says is kept or sent. It is off until you turn it on.

It hands something to another app only when you press for it: a shopping list to Memo (or, with
no Memo on the phone, to the app you pick), a timer to the clock app (its length, the recipe's name and the step number), a recipe as text or a file
to where you send it, the page a recipe came from to your browser. The About dialog's last line
opens a web address in your browser, and only when you press it.

## Permissions

- **Internet** — to fetch the recipe page you send it, and to sync with your Nextcloud once you
  have signed in to one; for nothing else.
- **Set an alarm** (`com.android.alarm.permission.SET_ALARM`) — Android requires it of any app
  that asks the clock app for a timer. It is not one you are asked for, and it lets the app ask
  for a timer, not read your alarms.
- The last is not one you are asked for either: Android's support library adds it to every app
  built with it (`DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`), so that the app's own internal
  messages can reach only the app itself.

<!-- shared-about privacy section -->
## Who we are

Recipes is made by wander wildwood, an independent developer: one person, not a company. wander wildwood is the data controller for anything the app itself handles, and that is very little. What you put in Recipes stays on your phone. The only things that go out are the requests described above: a request for the one recipe page whose address you give it, to that recipe site, carrying nothing about you or your recipes; and, once you sign in to a Nextcloud of your own, your recipes and the sync requests to Cookbook on that server, to that server alone. The developer receives nothing and holds no data about you.

## How to contact us

Write to email@wanderthe.dev about your data, this policy or anything else. The same address is in the app, under About.

## Your rights

If you are in the EU, the EEA or the UK, the GDPR gives you the right to:

- see the personal data held about you (access)
- have it corrected (rectification) or deleted (erasure)
- limit how it is used (restriction)
- object to its use (objection)
- get a copy to take elsewhere (portability)
- withdraw your consent at any time, where something rests on it
- complain to a data protection supervisory authority, for example the one where you live

Similar laws elsewhere, such as the CCPA in California, give you the right to know, delete and correct, and to opt out of the sale or sharing of your data. Nothing from Recipes is sold or shared.

Since Recipes keeps what it stores only on your phone, you can exercise most of these rights yourself: delete a recipe in the app, save every recipe to a file in Settings, sign out of Nextcloud, clear the app's data in Android's settings, or uninstall the app, which deletes all of it. For anything you cannot do yourself, write to the address above.

Recipes connects to the recipe sites you ask it to read. They are separate from this app and from its developer, and what they receive is covered by their own privacy policies; ask them about what they hold.

If you point Recipes at a server of your own, what that server keeps is yours to manage.
<!-- /shared-about privacy section -->

<!-- shared-about legal section -->
## Legal basis (EU / EEA and UK)

The app gives the developer no personal data, so the developer needs no legal basis for it under the GDPR. What the app does on this phone, it does for you and for your own use. When it contacts a service or a server, it does so to provide a feature you use (Article 6(1)(b) GDPR).

## How long data is kept

What the app keeps on this phone stays until you delete it, clear the app's data in Android's settings or uninstall the app. Anything saved, shared or synced outside the app stays there until it is removed there. How long a service or a server keeps a request is set by whoever runs it.

## Dark mode

When Home, the author's launcher, is on the phone, the app follows its dark mode switch. It asks Home only whether dark mode is on, and the answer stays on the phone.
<!-- /shared-about legal section -->
