{
  description = "Kinling shared nursery packaged as a native Waydroid/Rofi desktop app";

  inputs = {
    nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";
  };

  outputs =
    { self, nixpkgs }:
    let
      version = "0.1.0";
      apkHash = "sha256-MY6+T111XtEWXUoMnRk+EnAyhdOXR2Gd4hovbmBKpAw=";

      systems = [
        "x86_64-linux"
        "aarch64-linux"
      ];
      forAllSystems = nixpkgs.lib.genAttrs systems;

      mkKinling =
        pkgs:
        let
          apk = if builtins.pathExists ./Kinling.apk then ./Kinling.apk else pkgs.fetchurl {
            url = "https://github.com/Dynahimself/kinling-android/releases/download/v${version}/Kinling-v${version}.apk";
            hash = apkHash;
          };
          palette = builtins.readFile ./app/src/main/kotlin/dev/dyna/kinling/ui/theme/Palette.kt;
          colors = [ "grass" "graphite" "icing" "lemon" ];
          pigment = name: "#" + builtins.elemAt (builtins.match ".*val ${name} = 0xFF([0-9A-F]{6}).*" palette) 0;
          icon = pkgs.writeText "kinling.svg" (builtins.replaceStrings
            (map (name: "var(--${name})") colors) (map pigment colors) (builtins.readFile ./nix/kinling.svg));
          runtimePath = pkgs.lib.makeBinPath [
            pkgs.coreutils
            pkgs.gnugrep
            pkgs.gnused
            pkgs.libnotify
            pkgs.systemd
          ];
        in
        pkgs.stdenvNoCC.mkDerivation {
          pname = "kinling";
          inherit version;
          dontUnpack = true;

          nativeBuildInputs = [ pkgs.makeWrapper ];

          installPhase = ''
            runHook preInstall

            install -Dm644 ${apk} "$out/share/kinling/Kinling.apk"
            install -Dm644 ${icon} "$out/share/icons/hicolor/scalable/apps/kinling.svg"

            mkdir -p "$out/bin" "$out/share/applications"
            substitute ${./nix/launcher.sh} "$out/bin/kinling" \
              --replace-fail "@apkPath@" "$out/share/kinling/Kinling.apk" \
              --replace-fail "@version@" "${version}"
            chmod 0755 "$out/bin/kinling"

            wrapProgram "$out/bin/kinling" \
              --suffix PATH : "${runtimePath}"

            cat > "$out/share/applications/kinling.desktop" <<'EOF'
            [Desktop Entry]
            Type=Application
            Name=Kinling
            GenericName=Family Nursery
            Comment=A shared nursery for growing animal kids
            Exec=kinling
            Icon=kinling
            Categories=Game;KidsGame;
            Keywords=family;nursery;kinling;
            StartupWMClass=waydroid.dev.dyna.kinling
            Terminal=false
            EOF

            runHook postInstall
          '';

          meta = {
            description = "A shared nursery for growing animal kids (Waydroid native wrapper)";
            homepage = "https://github.com/Dynahimself/kinling-android";
            platforms = systems;
            mainProgram = "kinling";
          };
        };

      mkModule =
        { isHomeManager }:
        {
          config,
          lib,
          pkgs,
          ...
        }:
        let
          cfg = config.programs.kinling;
          defaultPkg = self.packages.${pkgs.stdenv.hostPlatform.system}.kinling;
        in
        {
          options.programs.kinling = {
            enable = lib.mkEnableOption "Kinling shared nursery (Waydroid native wrapper)";
            package = lib.mkOption {
              type = lib.types.package;
              default = defaultPkg;
              defaultText = lib.literalExpression "inputs.kinling.packages.\${pkgs.stdenv.hostPlatform.system}.kinling";
              description = "The Kinling package to install.";
            };
          };

          config = lib.mkIf cfg.enable (
            if isHomeManager then
              { home.packages = [ cfg.package ]; }
            else
              {
                environment.systemPackages = [ cfg.package ];
                virtualisation.waydroid.enable = lib.mkDefault true;
              }
          );
        };
    in
    {
      packages = forAllSystems (
        system:
        let
          pkgs = nixpkgs.legacyPackages.${system};
          kinling = mkKinling pkgs;
        in
        {
          inherit kinling;
          default = kinling;
        }
      );

      nixosModules = {
        kinling = mkModule { isHomeManager = false; };
        default = self.nixosModules.kinling;
      };

      homeManagerModules = {
        kinling = mkModule { isHomeManager = true; };
        default = self.homeManagerModules.kinling;
      };
    };
}
