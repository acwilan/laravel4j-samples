<!doctype html>
<html lang="en">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Greeting form</title>
    <link rel="stylesheet" href="/assets/greeting.css">
</head>
<body>
<main>
    <h1>Greeting form</h1>
    <#if name??>
        <p>Hello, ${name}!</p>
        <a href="/">Try another name</a>
    <#else>
        <form action="/greeting" method="post">
            <label for="name">Your name</label>
            <input id="name" name="name" autocomplete="given-name" maxlength="80" required<#if error??> aria-invalid="true" aria-describedby="name-error"</#if>>
            <#if error??>
                <p id="name-error" role="alert">${error}</p>
            </#if>
            <button type="submit">Say hello</button>
        </form>
    </#if>
</main>
</body>
</html>
