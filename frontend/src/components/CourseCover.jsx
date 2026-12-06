import React from 'react';

const defaultCover = '/course-cover.jpg';

export default function CourseCover({ src }) {
  return <img src={src || defaultCover} alt="" loading="lazy" onError={event => {
    const image = event.currentTarget;
    if (image.getAttribute('src') !== defaultCover) image.src = defaultCover;
  }} />;
}
