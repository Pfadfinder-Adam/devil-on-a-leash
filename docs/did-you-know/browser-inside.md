Up: [README.md](README.md)

# A browser that belongs to the app

**What you see.** You tap a link, and the site opens without leaving Instagram.

**What it means.** The app can add its own code to that site. The site did not ask for it. In version 460 we could read 117 such scripts. What some of them do: [form](form-before-send.md), [cookie answer](cookie-answer.md), [page text](page-reader.md), [login](login-noticed.md).

**What DOL does.** Asks first, then opens the link in your own browser.

<details>
<summary>Show more: where it was seen</summary>

Seen on iPhone in August 2022: the app added a file named pcm.js to other sites. Meta said it helps to count events and respects the choice about tracking. What was sent was not proven: [Felix Krause](https://krausefx.com/blog/ios-privacy-instagram-and-facebook-can-track-anything-you-do-on-any-website-in-their-in-app-browser).

On Android: Instagram for Android 460.0.0.45.74, read on 23 December 2026. The scripts lie in the app as plain text.

</details>
