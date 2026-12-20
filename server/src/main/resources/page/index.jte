@import platformaserver.platform.PlatformData
@import java.util.Collection

@param Collection<PlatformData> platforms

<head>
    <title>Platform - Index</title>
    @template.page.template.head()
</head>
<body id="main_container">
<div id="main-index">
    <span>Dostępne platformy (${platforms.size()})</span>
</div>
<div id="main-index">
    <div class="index_list_header">
        <div style="flex: 3 0 0px;">Nazwa (sUUID)</div>
        <div style="flex: 1 0 0px;">Właściciel</div>
        <div style="flex: 1 0 0px;">Ping</div>
        <div style="flex: 1 0 0px;">Status</div>
    </div>
    <div class="index_list_top">
        @for(var platform : platforms)
        <a href="/platform/${platform.uuid().toString()}" class="index_list_entry">
            <div style="flex: 3 0 0px;">${platform.name()} (${platform.uuid().toString().substring(0, 8)}) </div>
            <div style="flex: 1 0 0px;">${platform.owner()}</div>
            <div style="flex: 1 0 0px;">${platform.ping() == -1 ? "???" : String.valueOf(platform.ping())} ms</div>
            <div style="flex: 1 0 0px;">${platform.status()}</div>
        </a>
        @endfor
    </div>
</div>
</body>