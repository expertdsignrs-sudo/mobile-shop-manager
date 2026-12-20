# Base64 Encoder and Decoder

Encode text to Base64 or decode Base64 back to text. Handles Urdu and emoji (UTF-8) and URL-safe Base64. Runs in your browser.

Open the interactive page: https://knowlixa.com/tools/base64-encoder-decoder/

## Is Base64 encryption?

No. It only changes how data is written. Anyone can reverse it, so it gives no security.

## Does it work with Urdu or emoji?

Yes. Text is converted to UTF-8 first, so all characters round-trip correctly.

## What is URL-safe Base64?

A variant that replaces + and / with - and _ and drops the = padding, so it can be used inside web addresses.

## Why does decoding fail?

The input has characters outside the Base64 set, is cut short, or decodes to binary data rather than text.

