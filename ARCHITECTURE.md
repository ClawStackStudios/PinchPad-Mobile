# Architecture Blueprint — PinchPad©™ Mobile

The following blueprint maps the visual layout, folder hierarchy, and flow paths of the PinchPad mobile client.

```text
                               +-----------------------------+
                               |     MainActivity Entry      |
                               +--------------+--------------+
                                              |
                       +----------------------+----------------------+
                       | [Check Token Validity via Preference]       |
                       +----------------------+----------------------+
                                              |
                      YES                     |                      NO
                       +----------------------+----------------------+
                       |                                             |
                       v                                             v
        +--------------+--------------+               +--------------+--------------+
        |       DashboardScreen       |               |         LoginScreen         |
        +--------------+--------------+               +--------------+--------------+
                       |                                             |
          ADD/FILTER   |                                  VALIDATE   |
                       v                                             v
        +--------------+--------------+               +--------------+--------------+
        |   MainCanvas | SidebarMenu  |               |  ClawCrypto  |  AuthVM     |
        +-----------------------------+               +-----------------------------+
```

---

## 📂 Technical Folder Structure

```text
/app/src/main/java/com/example/
├── MainActivity.kt                  # Startup routing navigation orchestrator
├── GEMINI.md                        # Memory locks for source directories
├── security/
│   └── ClawCrypto.kt                # SHA-256 Hasing Utilities
├── data/
│   ├── local/
│   │   └── PreferencesManager.kt    # Secure key / setting caching
│   ├── model/
│   │   └── Models.kt                # REST API DTO Request/Response classes
│   └── remote/
│       ├── ApiService.kt            # Retrofit declaration paths
│       └── NetworkClient.kt         # Bearer Interceptor & token-refresh auth
└── ui/
    ├── theme/
    │   ├── Color.kt                 # Amber & deep-slate cosmic slate themes
    │   ├── Theme.kt                 # PinchPadTheme app injector
    │   └── Type.kt                  # Typography systems
    └── feature/
        ├── auth/
        │   ├── LoginScreen.kt       # Switchable segmented authentication UI
        │   ├── UploadFormContent.kt # Local JSON File Scanner picker elements
        │   └── PasteKeyFormContent.kt # Advanced pasting troubleshooting fields
        ├── dashboard/
        │   ├── DashboardScreen.kt   # Drawer layout & dialog togglers
        │   ├── SidebarContent.kt    # Menu lists containing dynamic Pots
        │   ├── SidebarItems.kt      # Sidebar element composables
        │   ├── MainCanvasContent.kt # Primary panels displaying cards
        │   ├── PearlItemCard.kt     # High-contrast Bookmark items card
        │   ├── AddPearlDialog.kt    # New bookmark form dialogue popup
        │   └── AddPotDialog.kt      # New directory form dialogue popup
        └── settings/
            └── SettingsScreen.kt    # Sovereign connection profiling & details
```
