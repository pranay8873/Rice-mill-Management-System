export function BrandLogo({
  className = 'h-8 w-8',
  variant = 'light',
}: {
  className?: string;
  variant?: 'light' | 'dark';
}) {
  const fillBg = variant === 'light' ? '#1e6b53' : '#154c3b';
  const grainPrimary = variant === 'light' ? '#e6be75' : '#d8a64e';
  const grainSecondary = variant === 'light' ? '#f5f6f3' : '#e9f2ee';

  return (
    <svg
      viewBox="0 0 36 36"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      className={className}
      aria-hidden="true"
    >
      <rect width="36" height="36" rx="9" fill={fillBg} />
      {/* Stylized rice stalk & twin grain emblem */}
      <path
        d="M18 27.5V10.5"
        stroke={grainSecondary}
        strokeWidth="1.9"
        strokeLinecap="round"
      />
      <path
        d="M18 11.5C15.5 9.8 14.5 7.6 15.8 5.8C17.6 7.1 18.6 9.3 18 11.5Z"
        fill={grainPrimary}
      />
      <path
        d="M18 11.5C20.5 9.8 21.5 7.6 20.2 5.8C18.4 7.1 17.4 9.3 18 11.5Z"
        fill={grainSecondary}
        fillOpacity="0.92"
      />
      <path
        d="M17.6 17.2C14.1 16.5 11.8 14.4 11.5 11.7C14.4 12.1 16.8 14.1 17.6 17.2Z"
        fill={grainSecondary}
        fillOpacity="0.92"
      />
      <path
        d="M18.4 17.2C21.9 16.5 24.2 14.4 24.5 11.7C21.6 12.1 19.2 14.1 18.4 17.2Z"
        fill={grainPrimary}
      />
      <path
        d="M17.6 22.8C14.1 22.1 11.8 20.1 11.5 17.4C14.4 17.8 16.8 19.8 17.6 22.8Z"
        fill={grainPrimary}
      />
      <path
        d="M18.4 22.8C21.9 22.1 24.2 20.1 24.5 17.4C21.6 17.8 19.2 19.8 18.4 22.8Z"
        fill={grainSecondary}
        fillOpacity="0.92"
      />
    </svg>
  );
}
