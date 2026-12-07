const isImageUrl = (icon: string) => icon.includes('/');

const looksLikeIconName = (icon: string) =>
  /^[a-z0-9._-]+$/i.test(icon) && icon.length > 2;

/** The manifest also allows a native icon name; that form renders nothing here, callers fall back. */
export const isRenderableAppIcon = (icon: string) => !looksLikeIconName(icon);

type Props = {
  /** Manifest icon string: an absolute image URL, or an emoji / short text. */
  icon?: string | null;
  size?: number;
  fontSize?: string | number;
};

export const AppIcon = ({ icon, size = 24, fontSize }: Props) => {
  if (!icon || !isRenderableAppIcon(icon)) return null;

  if (isImageUrl(icon)) {
    return (
      <img
        src={icon}
        alt=""
        referrerPolicy="no-referrer"
        style={{ width: size, height: size, objectFit: 'contain' }}
      />
    );
  }

  return (
    <span
      style={{
        fontSize: fontSize ?? `${size}px`,
        lineHeight: 1,
        display: 'inline-flex',
        alignItems: 'center',
        justifyContent: 'center',
      }}
    >
      {icon}
    </span>
  );
};
