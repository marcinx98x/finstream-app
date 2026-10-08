using System;
using System.Collections.Generic;
using System.Globalization;
using Jellyfin.Plugin.FinStream.Configuration;
using MediaBrowser.Common.Configuration;
using MediaBrowser.Common.Plugins;
using MediaBrowser.Model.Plugins;
using MediaBrowser.Model.Serialization;

namespace Jellyfin.Plugin.FinStream;

/// <summary>
/// FinStream companion plugin — admin-managed browse layout for FinStream clients.
/// </summary>
public class Plugin : BasePlugin<PluginConfiguration>, IHasWebPages, IHasPluginConfiguration
{
    /// <summary>
    /// Initializes a new instance of the <see cref="Plugin"/> class.
    /// </summary>
    /// <param name="applicationPaths">Instance of the <see cref="IApplicationPaths"/> interface.</param>
    /// <param name="xmlSerializer">Instance of the <see cref="IXmlSerializer"/> interface.</param>
    public Plugin(IApplicationPaths applicationPaths, IXmlSerializer xmlSerializer)
        : base(applicationPaths, xmlSerializer)
    {
        Instance = this;
    }

    /// <inheritdoc />
    public override string Name => "FinStream";

    /// <inheritdoc />
    public override Guid Id => Guid.Parse("a7c3e8f1-4b2d-4e9a-9c1f-8d6e5a4b3c2d");

    /// <summary>
    /// Gets the current plugin instance.
    /// </summary>
    public static Plugin? Instance { get; private set; }

    /// <summary>
    /// Gets the configuration, collapsing slot lists that a restart duplicated.
    /// Does not write the XML file; the next Save from the plugin page persists the repair.
    /// </summary>
    public new PluginConfiguration Configuration
    {
        get
        {
            var config = base.Configuration;
            config.CollapseRepeatedSlotCopies();
            return config;
        }
    }

    /// <inheritdoc />
    BasePluginConfiguration IHasPluginConfiguration.Configuration => Configuration;

    /// <inheritdoc />
    public IEnumerable<PluginPageInfo> GetPages()
    {
        return
        [
            new PluginPageInfo
            {
                Name = Name,
                EmbeddedResourcePath = string.Format(
                    CultureInfo.InvariantCulture,
                    "{0}.Configuration.configPage.html",
                    GetType().Namespace),
            },
        ];
    }
}
