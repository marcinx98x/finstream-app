/**
 * Wklej w konsoli Dashboard Jellyfin (F12) będąc zalogowanym.
 * Skopiuj cały wypisany JSON i wklej agentowi.
 */
(async function finstreamTop10Diagnose() {
  const out = { at: new Date().toISOString() };
  try {
    const top10 = await ApiClient.ajax({
      type: 'GET',
      url: ApiClient.getUrl('FinStream/Top10', { scope: 'home' }),
      dataType: 'json',
    });
    out.top10 = {
      scope: top10.scope,
      itemIdsCount: (top10.itemIds || []).length,
      itemIds: top10.itemIds || [],
      updatedAt: top10.updatedAt,
    };

    const cfg = await ApiClient.ajax({
      type: 'GET',
      url: ApiClient.getUrl('FinStream/BrowseConfig'),
      dataType: 'json',
    });
    const homeSlots = cfg.homeSlots || cfg.HomeSlots || [];
    out.browseConfig = {
      homeSlotKinds: homeSlots.map(function (s) {
        return s.kind || s.Kind;
      }),
      hasTop10Slot: homeSlots.some(function (s) {
        return (s.kind || s.Kind) === 'Top10';
      }),
      keys: Object.keys(cfg),
    };

    const userId = ApiClient.getCurrentUserId();
    out.userId = userId;
    out.hydrate = [];

    const ids = out.top10.itemIds.slice(0, 10);
    if (ids.length) {
      const batch = await ApiClient.ajax({
        type: 'GET',
        url: ApiClient.getUrl('Users/' + userId + '/Items', {
          Ids: ids.join(','),
          Recursive: true,
          Limit: ids.length,
          Fields: 'BasicSyncInfo',
        }),
        dataType: 'json',
      });
      out.hydrate.batchUsersItems = {
        requested: ids.length,
        returned: (batch.Items || batch.items || []).length,
        ids: (batch.Items || batch.items || []).map(function (i) {
          return i.Id || i.id;
        }),
      };

      let ok = 0;
      const perId = [];
      for (const id of ids) {
        try {
          const item = await ApiClient.ajax({
            type: 'GET',
            url: ApiClient.getUrl('Items/' + id, { UserId: userId }),
            dataType: 'json',
          });
          ok++;
          perId.push({ id: id, ok: true, name: item.Name || item.name, type: item.Type || item.type });
        } catch (e) {
          perId.push({ id: id, ok: false, error: String(e && e.status ? e.status : e) });
        }
      }
      out.hydrate.perIdOk = ok;
      out.hydrate.perId = perId;
    }

    out.verdict =
      !out.browseConfig.hasTop10Slot
        ? 'NO_TOP10_SLOT'
        : out.top10.itemIdsCount === 0
          ? 'PLUGIN_EMPTY'
          : out.hydrate.batchUsersItems.returned === 0 && out.hydrate.perIdOk === 0
            ? 'HYDRATE_ZERO'
            : out.hydrate.batchUsersItems.returned < 3 && out.hydrate.perIdOk < 3
              ? 'HYDRATE_WEAK_MIN3_HIDES_ROW'
              : 'DATA_OK_BUG_ELSEWHERE';
  } catch (e) {
    out.error = String(e);
  }
  console.log('FINSTREAM_DIAG_START');
  console.log(JSON.stringify(out, null, 2));
  console.log('FINSTREAM_DIAG_END');
  return out;
})();
