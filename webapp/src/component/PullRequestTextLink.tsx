import { Link } from '@mui/material';

type Props = {
  href?: string;
  children?: React.ReactNode;
};

export const PullRequestTextLink = ({ href, children }: Props) => (
  <Link href={href} target="_blank" rel="noreferrer noopener">
    {children}
  </Link>
);
