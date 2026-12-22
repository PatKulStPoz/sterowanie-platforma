const ws = new WebSocket("/api/platform/" + window.uuid + "/ws");

const statusElement = document.getElementById("status");
const pingElement = document.getElementById("ping");
const lastPingTimeElement = document.getElementById("last_ping_time");
const currentValuesElement = document.getElementById("current_values");
const chartsElement = document.getElementById("graphs");
const term = document.getElementById("terminal");
const termWind = document.getElementById("terminal_window")

let lastPingTime = -1;

const dataHolder = new Map();


function log(...data) {
    console.log(data);
    const shouldScroll = termWind.scrollHeight - termWind.clientHeight <= termWind.scrollTop + 1;
    for (const i of data) {
        const span = document.createElement("span")
        span.textContent = i;
        term.appendChild(span)
    }
    if (shouldScroll) {
        termWind.scrollTop = termWind.scrollHeight - termWind.clientHeight;
    }
}

function error(...data) {
    console.error(data);
    const shouldScroll = termWind.scrollHeight - termWind.clientHeight <= termWind.scrollTop + 1;
    for (const i of data) {
        const span = document.createElement("span")
        span.textContent = i;
        span.style.color = "red"
        term.appendChild(span);
    }
    if (shouldScroll) {
        termWind.scrollTop = termWind.scrollHeight - termWind.clientHeight;
    }
}

const inputField = document.getElementById("terminal_input");
const sendButton = document.getElementById("terminal_button");

function sendCommand(command) {
    if (ws.readyState === ws.OPEN) {
        ws.send(JSON.stringify({
            type: "command",
            value: command
        }));
        log(`EXEC>${command}`);
    } else {
        log(`[WEB] Failed to sent '${command}' command! Not connected!`);
    }
}

window.sendCommand = sendCommand;

inputField.addEventListener("keypress", function (event) {
    if (event.key === "Enter") {
        event.preventDefault();

        sendButton.click();
    }
});

sendButton.onclick = () => {
    if (inputField.value === '') {
        return;
    }

    sendCommand(inputField.value)
    inputField.value = "";
}


function buttonSelect(button, clazz) {
    for (let b of document.getElementsByClassName(clazz)) {
        b.classList.remove("selected")
    }
    button.classList.add("selected");
}

window.buttonSelect = buttonSelect;

ws.onopen = () => {

}

ws.onmessage = (ctx) => {
    const obj = JSON.parse(ctx.data);

    if (obj.type === 'status_update') {
        if ('status' in obj) {
            statusElement.textContent = obj.status;
        }
        if ('ping' in obj) {
            pingElement.textContent = obj.ping === -1 ? "???" : obj.ping;
        }
        if ('last_ping_time' in obj) {
            lastPingTime = obj.last_ping_time;
        }

    } else if (obj.type === 'command_output') {
        log(obj.value);
    } else if (obj.type === 'heartbeat') {
        ws.send(JSON.stringify(obj));
    } else if (obj.type === 'config') {
        dataHolder.clear();
        chartsElement.innerHTML = "";
        currentValuesElement.innerHTML = "";

        for (const conf of obj.entries) {
            let chart = null;
            const dataElement = document.createElement("span");

            {
                dataElement.textContent = "---";

                const wrap = document.createElement("div");

                const name = document.createElement("strong");
                name.textContent = conf.name;
                wrap.append(name, ": ", dataElement, " " + conf.unit)
                currentValuesElement.appendChild(wrap);
            }

            if (conf.type === "NUMERIC") {
                const div = document.createElement("div");
                div.classList.add("box")
                div.classList.add("graphs")
                chartsElement.append(div)

                const canvas = document.createElement("canvas");
                canvas.id = "chart_" + conf.id;
                canvas.width = 800
                canvas.height = 500

                div.appendChild(canvas)

                chart = new Chart(canvas, {
                    type: 'line',
                    data: {
                        //labels: [],
                        datasets: [{data: []}]
                    },
                    options: {
                        responsive: true,
                        scales: {
                            x: {
                                title: {
                                    display: true,
                                    text: 'Czas'
                                },
                                type: 'time',
                                time: {
                                    displayFormats: {
                                        millisecond: 'HH:mm:ss.SSSS',
                                        second: 'HH:mm:ss',
                                        minute: 'HH:mm',
                                        hour: 'HH:mm',
                                        day: 'dd.MM HH:mm',
                                        month: 'yyyy.dd.MM HH:mm'
                                    }
                                },
                                bounds: 'ticks'
                            },
                            y: {
                                title: {
                                    display: true,
                                    text: 'Wartość (' +conf.unit + ')'
                                }
                            }
                        },
                        plugins: {
                            title: {
                                display: true,
                                text: conf.name
                            },
                            legend: {
                                display: false
                            },
                            zoom: {
                                zoom: {
                                    wheel: {
                                        enabled: true,
                                    },
                                    pinch: {
                                        enabled: true
                                    },
                                    mode: 'xy',
                                    limits: {
                                        x: {min: 'original', max: 'original', minRange: 60 * 1000},
                                    }
                                },
                                pan: {
                                    enabled: true
                                },
                                limits: {
                                    x: {
                                        minRange: 60 / (conf.updateRateMs / 1000)
                                    }
                                }
                            }
                        }
                    }
                });


                const resetButton = document.createElement("button");
                resetButton.textContent = "Reset Zoom"
                resetButton.addEventListener("click", () => {
                    chart.resetZoom();
                })

                div.appendChild(resetButton);
            }

            const data = {
                config: conf,
                dataElement: dataElement,
                chart: chart
            }
            console.log(data)
            dataHolder.set(conf.id, data);
        }
    } else if (obj.type === 'data') {
        const time = obj.at;
        for (const id in obj.values) {
            const data = dataHolder.get(id);
            if (data != null) {
                data.dataElement.textContent = data.config.type == "NUMERIC" ? Number(obj.values[id]).toFixed(2) : obj.values[id];
                if (data.chart) {
                    data.chart.data.datasets[0].data.push({x: time, y: Number(obj.values[id])});
                    //data.chart.pan({x: -data.chart.scales.x.width / data.chart.scales.x.ticks.length});
                    data.chart.update();
                }
            }
        }
    } else if (obj.type === 'data_initial') {
        for (const entry of obj.values) {
            const time = entry.at;
            for (const id in entry.values) {
                const data = dataHolder.get(id);
                if (data != null) {
                    data.dataElement.textContent = data.config.type == "NUMERIC" ? Number(obj.values[id]).toFixed(2) : obj.values[id];
                    if (data.chart) {
                        data.chart.data.datasets[0].data.push({x: time, y: Number(obj.values[id])});
                    }
                }
            }
        }

        for (const data of dataHolder.values()) {
            if (data.chart) {
                data.chart.update();
            }
            //data.chart.pan({x: -99999999999 });
        }
    }
}

setInterval(() => {
    if (lastPingTime === -1) {
        lastPingTimeElement.textContent = "Nigdy";
    } else {
        let czas = (Date.now() - lastPingTime) / 1000;
        if (czas < 60) {
            lastPingTimeElement.textContent = `${czas.toFixed(1)} sek.`
        } else {
            czas /= 60;
            if (czas < 60) {
                lastPingTimeElement.textContent = `${czas.toFixed(1)} min.`
            } else {
                czas /= 60;
                if (czas < 24 * 2) {
                    lastPingTimeElement.textContent = `${czas.toFixed(1)} godz.`
                } else {
                    czas /= 24;
                    lastPingTimeElement.textContent = `${czas.toFixed(1)} dni.`
                }
            }
        }
    }
}, 100)


