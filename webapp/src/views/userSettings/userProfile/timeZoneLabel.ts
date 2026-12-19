export const timeZoneLabel = (zone: string, date = new Date()) => {
  const offset = new Intl.DateTimeFormat('en-US', {
    timeZone: zone,
    timeZoneName: 'longOffset',
  })
    .formatToParts(date)
    .find((part) => part.type === 'timeZoneName')
    ?.value.replace('GMT', '');
  return `(UTC${offset || '+00:00'}) ${zone}`;
};
