Up: [README.md](README.md)

# It has your form before you send it

**What you see.** You open a shop from Instagram and start to fill in your name and address. Then you change your mind and close it.

**What it means.** The app's autofill script can hand your name, email, phone and address to the Instagram app while you type, before you press Send. In our test it did not hand over the password, the card number or a search.

**What Meta says, and what it leaves out.** Meta says that for ads it uses the address of the site, the time, which fields you filled in with autofill and whether the form was sent. On that page it does not say that the text itself reaches the app before you press Send. [How we use autofill, Meta](https://www.meta.com/help/meta-pay/1896636927418202/), read on 23 December 2026.

**What DOL does.** Asks first, then opens other sites in your own browser, so the app's scripts are not there. To switch autofill off in the app: Instagram's browser settings.

<details>
<summary>Show more: where it was seen</summary>

Our own test with invented data. The script comes from Meta's public address connect.facebook.net/en_US/iab.autofill.beta.enhanced.js, and this address stands in the app. An older script next to it (iab.autofill.js) handed the text over only at Send. You can repeat it: [form-test.js](repeat/form-test.js).

Not known: whether the app sends the text on to Meta, and on which phones the script is on. A normal password manager also reads forms; the difference is that here you did not choose one.

</details>
