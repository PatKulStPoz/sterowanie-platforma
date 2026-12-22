@import platformaserver.platform.PlatformData

@param PlatformData platform

<head>
    <title>${platform.name()} - Control</title>
    @template.page.template.head()
    <script>window.uuid = "${platform.uuid().toString()}"</script>
</head>
<body>
    <div class="box" id="header">
        <span id="title">${platform.name()}</span>
        <span id="websocket">Bateria: <span id="state:battery_percentage">???</span>%</span>
        <span id="websocket">Ping: <span id="ping">???</span> ms
            (<span id="last_ping_time">???</span>)</span>
        <span id="websocket">Status: <span id="status">${platform.status()}</span></span>
    </div>
    <div id="center_holder">
        <div class="box" id="current_values">
        </div>
        <div class="box" id="buttons">
            <div>
                <button type="button" onclick="k = ''; buttonSelect(this, 'wheel_selector')" class="wheel_selector selected" >Oba koła</button>
                <button type="button" onclick="k = 'l:'; buttonSelect(this, 'wheel_selector')" class="wheel_selector">Lewe koło</button>
                <button type="button" onclick="k = 'r:'; buttonSelect(this, 'wheel_selector')"  class="wheel_selector">Prawe koło</button>
            </div>
            <hr>
            @raw
            <div>
                <button type="button" onclick="sendCommand(`${k}start now`);">Start</button>
                <button type="button" onclick="sendCommand(`${k}stop now`);">Stop</button>
                <button type="button" onclick="sendCommand(`${k}setbrake 0`);">Zwolnij hamulce</button>
                <button type="button" onclick="sendCommand(`${k}setbrake 1`);">Zaciśnij hamulce</button>
                <button type="button" onclick="sendCommand(`${k}setdir f`);">Przód</button>
                <button type="button" onclick="sendCommand(`${k}setdir b`);">Tył</button>
                <button type="button" onclick="sendCommand(`${k}reset`);">Reset</button>

            </div>
            <div>
                <button type="button" onclick="sendCommand(`${k}setlevel 0 now`);">Moc silnika 0%</button>
                <button type="button" onclick="sendCommand(`${k}setlevel 25 now`);">Moc silnika 25%</button>
                <button type="button" onclick="sendCommand(`${k}setlevel 50 now`);">Moc silnika 50%</button>
                <button type="button" onclick="sendCommand(`${k}setlevel 75 now`);">Moc silnika 75%</button>
                <button type="button" onclick="sendCommand(`${k}setlevel 100 now`);">Moc silnika 100%</button>
            </div>
            <div>
                <button type="button" onclick="sendCommand(`${k}rotate 30;${k}waitf`);">Obrót kołem 30°</button>
                <button type="button" onclick="sendCommand(`${k}rotate 60;${k}waitf`);">Obrót kołem 60°</button>
                <button type="button" onclick="sendCommand(`${k}rotate 90;${k}waitf`);">Obrót kołem 90°</button>
                <button type="button" onclick="sendCommand(`${k}rotate 180;${k}waitf`);">Obrót kołem 180°</button>
                <button type="button" onclick="sendCommand(`${k}rotate 360;${k}waitf`);">Obrót kołem 360°</button>
            </div>
            @endraw
        </div>
        <div id="terminal_box">
            <div id="terminal_window"><div id="terminal"></div></div>
            <div id="terminal_send">
                <input type="text" id="terminal_input" name="command" />
                <button id="terminal_button">Wyślij</button>
            </div>
        </div>
    </div>
    <div id="center_holder">
        <div id="graphs">

        </div>
    </div>
    <script src="https://cdn.jsdelivr.net/npm/chart.js@4.6.3/dist/chart.umd.js"></script>
    <script src="https://cdn.jsdelivr.net/npm/chartjs-plugin-zoom@3.0.2/dist/chartjs-plugin-zoom.js"></script>
    <script src="https://cdn.jsdelivr.net/npm/chartjs-adapter-date-fns@3.0.0/dist/chartjs-adapter-date-fns.bundle.js"></script>

    <script src="/platform.js" type="module"></script>
    <script>
        var k = '';
    </script>
</body>

</html>